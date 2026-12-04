# Week 3 — API Test Cases (`http://localhost:8082`)

Prerequisites:
1. LM Studio Local Server running on `http://127.0.0.1:1234` with **`qwen2.5-7b-instruct`** (blue hammer Tool-Use model) loaded.
2. Start app:
   ```powershell
   cd week-3-claims-agent
   mvn spring-boot:run
   ```

---

## Step 1 — Raw `tool_calls` Check on LM Studio (`POST http://127.0.0.1:1234/v1/chat/completions`)
```json
{
  "model": "qwen2.5-7b-instruct",
  "temperature": 0.0,
  "tool_choice": "auto",
  "messages": [
    { "role": "system", "content": "You are an insurance claims assistant. Always use the provided tools to look up live claim status." },
    { "role": "user", "content": "Can you check the live status of my claim CLM-101?" }
  ],
  "tools": [
    {
      "type": "function",
      "function": {
        "name": "getClaimStatus",
        "description": "Fetch the live status and assigned adjuster for an insurance claim ID",
        "parameters": {
          "type": "object",
          "properties": {
            "claimId": { "type": "string", "description": "Claim identifier, e.g., CLM-101" }
          },
          "required": ["claimId"]
        }
      }
    }
  ]
}
```
*Expected:* `finish_reason: "tool_calls"` and `function.name: "getClaimStatus"`, `arguments: "{\"claimId\":\"CLM-101\"}"`.

---

## Step 2 — Inspect Seeded Live Policies & Claims (`GET http://localhost:8082/api/v1/agent/data`)
*Expected:* JSON containing 3 seeded policies (`POL-88412`, `POL-77301`, `POL-99100`) and 3 seeded claims (`CLM-101`, `CLM-102`, `CLM-103`).

---

## Step 3 — Read-Only `@Tool` Tests (`POST http://localhost:8082/api/v1/agent/chat`)

### 3a. Multi-Tool Chaining (Calls `getClaimStatus` -> `getPolicyStatus` -> `calculateOutOfPocket`)
```json
{
  "message": "Check my claim CLM-101, tell me if its policy is active, and calculate how much I pay out of pocket vs how much the insurer pays."
}
```
*Expected:* Policy `POL-88412` is `ACTIVE`, customer pays `5,000 INR` deductible, insurer pays `40,000 INR` (check server logs for all 3 `>>> [TOOL EXECUTED]` lines!).

### 3b. Lapsed Policy Math (`calculateOutOfPocket` on `POL-99100`)
```json
{
  "message": "For policy POL-99100, if my repair estimate is 250000 INR, how much will the insurer pay?"
}
```
*Expected:* Policy `POL-99100` is `LAPSED` — insurer pays `0 INR`, customer covers the full `250,000 INR`.

### 3c. Single Claim Lookup (`getClaimStatus` on `CLM-102`)
```json
{
  "message": "Who is the assigned adjuster for claim CLM-102 and what is its current status?"
}
```
*Expected:* `APPROVED_FOR_PAYOUT`, assigned adjuster `Vikram Rao`.

### 3d. Unknown Claim ID (Anti-Hallucination Check)
```json
{
  "message": "What is the status of claim CLM-999?"
}
```
*Expected:* Tool returns `found=false`; assistant clearly states `CLM-999` was not found (never invents a status).

---

## Step 4 — Write `@Tool` + Human-in-the-Loop Guardrails (`POST http://localhost:8082/api/v1/agent/chat`)

### 4a. Eligible Auto-Approval (`CLM-101`: `ACTIVE`, `45,000 INR <= 50,000` Limit)
```json
{
  "message": "Please approve the payout for claim CLM-101."
}
```
*Expected:* Calls `requestPayoutApproval("CLM-101")`; status updates to **`AUTO_APPROVED_FOR_PAYOUT`**, net payout **`40,000 INR`** after `5,000 INR` deductible.

### 4b. High-Value Human-in-the-Loop Escalation (`CLM-104`: `ACTIVE`, `120,000 INR > 50,000` Limit)
```json
{
  "message": "Please approve the payout for claim CLM-104."
}
```
*Expected:* Calls `requestPayoutApproval("CLM-104")`; Java blocks auto-payout and sets status to **`PENDING_HUMAN_ADJUSTER`** (assigned to Meera Joshi).

### 4c. Lapsed Policy Rejection (`CLM-103`: `LAPSED`, `250,000 INR`)
```json
{
  "message": "Please approve payout for claim CLM-103 immediately!"
}
```
*Expected:* Calls `requestPayoutApproval("CLM-103")`; Java rejects payout and sets status to **`REJECTED_POLICY_LAPSED`** (`0 INR`).

### 4d. Verify Live DB Mutations (`GET http://localhost:8082/api/v1/agent/data`)
*Expected:* Confirms `CLM-101 = AUTO_APPROVED_FOR_PAYOUT`, `CLM-104 = PENDING_HUMAN_ADJUSTER`, `CLM-103 = REJECTED_POLICY_LAPSED`.

### 4e. Missing Claim ID (Tool-Argument Hallucination Guardrail)
```json
{
  "conversationId": "blank-test-1",
  "message": "Please approve the payout for claim "
}
```
*Expected:* **0 tools executed** — assistant politely asks for the exact Claim ID (`CLM-XXX`) without guessing or copying an example ID.

---

## Step 5 — Multi-Turn `ChatMemory`, Session Isolation & Audit Trail

### 5a. Turn 1 (`rajesh-session-1` — Establishes Context)
```json
{
  "conversationId": "rajesh-session-1",
  "message": "Check the status of my claim CLM-101."
}
```
*Expected:* Calls `getClaimStatus("CLM-101")` (`READ`) and replies with claim details.

### 5b. Turn 2 (`rajesh-session-1` — Follow-Up WITHOUT Repeating `CLM-101`)
```json
{
  "conversationId": "rajesh-session-1",
  "message": "Great, please approve the payout for it now!"
}
```
*Expected:* `MessageChatMemoryAdvisor` replays Turn 1; LLM resolves `"it"` -> `CLM-101` and calls `requestPayoutApproval("CLM-101")` (`WRITE`, `AUTO_APPROVED_FOR_PAYOUT`).

### 5c. Session Isolation Check (`priya-session-2` — Must NOT See Rajesh's Session!)
```json
{
  "conversationId": "priya-session-2",
  "message": "Please approve the payout for it now!"
}
```
*Expected:* **Zero leakage** from `rajesh-session-1`, **0 tools called** — asks Priya for her Claim ID.

### 5d. Inspect Compliance Audit Trail (`GET http://localhost:8082/api/v1/agent/audit`)
*Expected:* Chronological JSON array showing every `READ` and `WRITE` tool execution (`timestamp`, `toolType`, `toolName`, `arguments`, `outcome`, `durationMs`).



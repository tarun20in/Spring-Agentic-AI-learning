# Week 3 Notebook: Tool Calling (`@Tool`), HITL Guardrails, ChatMemory & MCP Server

## 1. What We Built
A production-patterned **Insurance Claims Agent + MCP Server** (`week-3-claims-agent`, Spring Boot `3.5.0`, Java 17, Spring AI `1.0.0`) running **100% locally** on port `8082` against **LM Studio (`qwen2.5-7b-instruct` — Tool-Use model)**:

```text
Customer / Adjuster Request: POST /api/v1/agent/chat { conversationId, message }
        │
        ▼
[1. MessageChatMemoryAdvisor]   ──► Sliding window (max 10 msgs) isolated per conversationId
        │
        ▼
[2. Spring AI Agent Loop]       ──► Sends prompt + tools[] menu to qwen2.5-7b-instruct
        │                           Loops while finish_reason == "tool_calls"
        ├──► InsuranceReadTools (READ-ONLY)
        │      • getPolicyStatus(policyId)
        │      • getClaimStatus(claimId)
        │      • calculateOutOfPocket(policyId, estimate)  [Deterministic BigDecimal math!]
        │
        └──► ClaimActionTools (WRITE + HITL GUARDRAILS)
               • requestPayoutApproval(claimId)
                   - Invalid/Missing ID  -> Rejected (zero hallucination)
                   - LAPSED Policy       -> REJECTED_POLICY_LAPSED
                   - Amount > 50,000 INR -> PENDING_HUMAN_ADJUSTER (Human-in-the-Loop!)
                   - ACTIVE & <= 50,000  -> AUTO_APPROVED_FOR_PAYOUT
        │
        ▼
[3. ToolAuditService]           ──► Logs READ/WRITE, args, outcome, durationMs -> GET /api/v1/agent/audit

EXTERNAL MCP CLIENTS (Claude / Cursor / Other Spring Apps / LM Studio mcp.json):
  GET /sse  <──>  POST /mcp/message?sessionId=...  ──► McpServerConfig (Exposes all 4 @Tools!)
```

### Endpoints
| Method & Path | Purpose |
|---|---|
| `GET /api/v1/agent/data` | View seeded live in-memory policies & claims (`ClaimsRepository`) |
| `POST /api/v1/agent/chat` | Multi-turn AI Claims Agent with `conversationId`, Read/Write `@Tool`s, and HITL guardrails |
| `GET /api/v1/agent/audit` | Compliance audit log of every tool call (`timestamp`, `toolType`, `toolName`, `arguments`, `outcome`, `durationMs`) |
| `GET /sse` & `POST /mcp/message` | Live **MCP (Model Context Protocol) Server** exposing all 4 tools to external AI clients |

---

## 2. Core Concepts Learned (Java Architect Translation)
- **Tool Calling on the Wire (`finish_reason: "tool_calls"`):** The LLM **never** touches your database or runs Java code. It returns a JSON request (`function.name` + `arguments`), **your Java app** executes the method, and Spring AI sends the result back as `role: "tool"`.
- **Model Capability Matters:** Not all local GGUFs support native `tools[]` — `qwen2.5-vl-7b-instruct` ignored `tools[]`, whereas **`qwen2.5-7b-instruct`** (Tool-Use badge) chained 3 tools automatically (`getClaimStatus` → `getPolicyStatus` → `calculateOutOfPocket`).
- **Read vs. Write Tool Segregation:** Keep read-only `InsuranceReadTools` strictly separate from mutating `ClaimActionTools` so write actions can enforce RBAC, approval limits (`<= 50,000 INR`), and Human-in-the-Loop (`PENDING_HUMAN_ADJUSTER`).
- **Tool-Argument Hallucination (Real Bug We Caught!):** Never put a real ID like `CLM-101` inside `@ToolParam` examples! When a user omits their ID, a 7B model can copy the example ID and act on the wrong claim. Fix with **2 layers**: abstract format (`CLM-XXX`) + Missing-ID prompt rule + deterministic Java regex/JWT ownership check.
- **Multi-Turn `ChatMemory` (`MessageWindowChatMemory`):** Keyed by `conversationId` with a bounded window (`maxMessages(10)`) to prevent unbounded token costs and guarantee zero cross-user session leakage (`rajesh-session-1` vs. `priya-session-2`).
- **MCP (Model Context Protocol — "USB-C for AI Tools"):** Adding `spring-ai-starter-mcp-server-webmvc` + `MethodToolCallbackProvider` turned our 4 `@Tool`s into an auto-discoverable MCP server over `/sse` (`initialize` → `tools/list` → `tools/call`) with zero duplicate code.

---

## 2B. MCP Server & Client Quick Reference (How Clients Connect)

### 1. Live SSE Protocol Flow
1. Client opens `GET http://127.0.0.1:8082/sse` → Server returns `event: endpoint` + `data: /mcp/message?sessionId=<uuid>`.
2. Client sends JSON-RPC `POST /mcp/message?sessionId=<uuid>`:
   - `initialize` → Server advertises `insurance-claims-mcp-server` v1.0.0 (`tools` capability).
   - `tools/list` → Auto-discovers all 4 `@Tool` JSON schemas (`getPolicyStatus`, `getClaimStatus`, `calculateOutOfPocket`, `requestPayoutApproval`).
   - `tools/call` → Executes the Java method on `:8082`, writes to `ToolAuditService`, and streams the result back over `/sse`.

### 2. Connecting Another Spring Boot Microservice (MCP Client)
Add `spring-ai-starter-mcp-client` in the client microservice's `pom.xml`, configure `application.yml`:
```yaml
spring:
  ai:
    mcp:
      client:
        sse:
          connections:
            claims-server:
              url: http://localhost:8082
```
Then inject `ToolCallbackProvider` into `ChatClient.defaultToolCallbacks(mcpTools)` — **zero shared JARs or duplicated tool code**.

### 3. Connecting LM Studio as an MCP Client (`mcp.json`)
While `week-3-claims-agent` is running on port `8082`, add to LM Studio's `mcp.json` and toggle `insurance-claims` **ON** via the chat hammer icon:
```json
{
  "mcpServers": {
    "insurance-claims": {
      "url": "http://127.0.0.1:8082/sse"
    }
  }
}
```

### 4. Production / ARB Security Checklist for MCP
- Protect `/sse` and `/mcp/message` with **OAuth2 / JWT / mTLS** (Spring Security).
- Enforce **RBAC scopes** separating read-only tools (`claims:read`) from mutating tools (`claims:write`), and verify `claim.ownerId().equals(jwtUser)` in Java.
- Behind Kubernetes Ingress / Load Balancers, enable **sticky sessions** for `/sse` or adopt MCP's stateless **Streamable HTTP** transport.

---

## 3. Enterprise Architect Bonus: LangChain, LangGraph & AI FinOps
- **LangChain vs. Spring AI vs. LangChain4j:** Python LangChain ≈ Java Spring AI / LangChain4j. Standardize on **Spring AI** for Spring Boot microservices (auto-config, Micrometer, MCP); consider **LangChain4j** only for non-Spring runtimes or complex multi-agent graphs.
- **AI Agent vs. LangGraph:**
  - **AI Agent (Week 3):** LLM in a `ReAct` (`Reason → Act → Observe`) tool-calling loop.
  - **LangGraph (Java analogy: Spring State Machine / Camunda BPMN):** Explicit directed graph with conditional edges + Postgres checkpointing so workflows can pause for days awaiting Human-in-the-Loop approval and resume cleanly.
- **Reducing IT & AI Costs (AI FinOps):**
  1. **Model Routing (60–80% savings):** Small 7B/Flash models for routine extraction & tool routing; frontier models only for complex disputes.
  2. **Redis Semantic Caching (40–60% savings):** Cache repeated policy FAQ embeddings/answers for `$0` 10ms hits.
  3. **Short-Circuiting:** `@Valid` rejects bad requests (0 tokens); 0-match RAG short-circuits before calling the Chat LLM.
  4. **Right Tool for the Job:** Classic ML (`XGBoost`, `<$0.0001/call`) for tabular fraud/pricing instead of LLMs.

---

## 4. Week 3 Architect Interview Checkpoint
1. **Q: How do you prevent an AI Agent from approving an unauthorized ₹500,000 claim?**
   - *Key points:* Never rely on prompts alone. Segregate read vs. write `@Tool`s, enforce hard financial thresholds (`<= 50,000 INR`), active-policy checks, and Spring Security JWT user-ownership checks **inside deterministic Java**, route exceptions to `PENDING_HUMAN_ADJUSTER`, and record every call in an append-only audit log.
2. **Q: What is Tool-Argument Hallucination and how do you stop it?**
   - *Key points:* When required IDs are missing, smaller LLMs can copy example IDs from tool schemas. Never put real IDs in `@ToolParam` descriptions, instruct the model to ask for missing IDs without calling tools, and validate ID format + user ownership deterministically in Java.
3. **Q: When should you use MCP instead of local `@Tool` classes?**
   - *Key points:* Use local `@Tool`s when tools are private to one microservice. Expose an **MCP Server** (`spring-ai-starter-mcp-server-webmvc`) when multiple AI apps (chatbots, co-pilots, IDEs, Python/Java agents) need to share the same centrally governed, audited tools without duplicating code—protected by OAuth2/mTLS in production.

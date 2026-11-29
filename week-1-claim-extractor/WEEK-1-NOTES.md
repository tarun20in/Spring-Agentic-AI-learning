# Week 1 Notebook: Structured Insurance Claim Extraction (Spring Boot + Spring AI + LM Studio)

## 1. What We Built
A production-patterned Spring Boot (`3.5.0`, Java 17) + Spring AI (`1.0.0`) microservice running **100% locally** against **LM Studio** (`qwen2.5-vl-7b-instruct` at `http://127.0.0.1:1234`):

```text
Customer Message (Unstructured Text)
        │
        ▼
[1. @Valid Input Guard]         ──► Rejects blank / >4000-char payloads (HTTP 400, 0 tokens spent)
        │
        ▼
[2. Spring AI ChatClient]       ──► defaultSystem() + <claim_message> delimiter + BeanOutputConverter
        │                           (Calls local LM Studio over OpenAI-compatible HTTP API)
        ▼
[3. ClaimIntakeDto (Record)]    ──► Strongly typed JSON (BigDecimal, ClaimType enum, null for missing)
        │
        ▼
[4. ClaimValidationService]     ──► Deterministic Java rules (regex, LocalDate, injury & >100k escalation)
        │
        ▼
ClaimExtractionResponse         ──► READY_FOR_PROCESSING | NEEDS_INFO | NEEDS_HUMAN_REVIEW
```

### Endpoints
| Method & Path | Purpose |
|---|---|
| `GET /api/v1/ai/ask?question=...` | Step 2 minimal `ChatClient` smoke test |
| `POST /api/v1/claims/analyze` | Step 3 system-prompt guardrails returning bulleted text |
| `POST /api/v1/claims/extract` | Step 4–5 structured `ClaimIntakeDto` + deterministic Java validation & triage |

---

## 2. Core Concepts Learned (Java Architect Translation)
- **LLM on the Wire:** Just a stateless REST endpoint (`POST /v1/chat/completions`). No server-side session—your Java app owns any conversation state.
- **Tokens (`prompt_tokens` + `completion_tokens`):** Drives latency locally and billing in cloud LLMs.
- **`temperature: 0.0`:** Deterministic next-token selection—mandatory for enterprise JSON extraction.
- **`finish_reason: "stop"` vs. `"length"`:** Always watch for `"length"` (truncated response = broken JSON).
- **Provider Portability ("JDBC for LLMs"):** Zero OpenAI/LM Studio imports in Java services—`ChatClient` lets you swap LM Studio → Azure OpenAI / AWS Bedrock / vLLM via config + starter.
- **System Prompt + XML Delimiters:** `defaultSystem()` enforces app rules; wrapping untrusted user text in `<claim_message>{message}</claim_message>` helps defend against **Prompt Injection** (probabilistic defense, never 100% alone).
- **`.entity(ClaimIntakeDto.class)`:** Spring AI's `BeanOutputConverter` generates a JSON Schema from your Java `record` + `@JsonPropertyDescription` annotations, injects it into the prompt, and deserializes the response with Jackson.
- **The 3-Bucket Rule (Where Rules Live in Insurance AI):**
  1. **Hard Legal/Compliance Guardrails (~20–200 rules):** Deterministic Java / Drools (100% exact, auditable).
  2. **50,000 Unstructured Policy Clauses (PDFs):** GenAI + **RAG** *(Week 2)*.
  3. **50,000 Hidden Statistical Patterns (Fraud/Pricing):** Classic ML (**XGBoost + SHAP**) *(Week 4)*.

---

## 3. How to Run & Test Locally
1. Ensure **LM Studio** has `qwen2.5-vl-7b-instruct` loaded and **Developer → Local Server** running on port `1234`.
2. Run tests and start the Spring Boot app:
   ```powershell
   cd "c:\work\AI-ML learn -tarun\week-1-claim-extractor"
   mvn test
   mvn spring-boot:run
   ```
3. Test `POST /api/v1/claims/extract` in PowerShell:
   ```powershell
   $body = @{ message = "Hello, Rajesh Sharma here. Policy POL-88412. On 2026-11-20 a storm branch smashed my windshield. Garage quoted 45000 rupees. Nobody was hurt." } | ConvertTo-Json
   Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/v1/claims/extract" -Method Post -ContentType "application/json" -Body $body | ConvertTo-Json -Depth 5
   ```

---

## 4. Week 1 Architect Interview Checkpoint
1. **Q: How do you guarantee an LLM returns valid JSON matching your downstream microservice contract?**
   - *Key points:* Set `temperature: 0.0`, use Spring AI `.entity(Record.class)` with `@JsonPropertyDescription` (JSON Schema injection via `BeanOutputConverter`), check `finish_reason`, and still validate the resulting DTO in deterministic Java (`@Valid`, regex, date checks) with a graceful fallback if parsing fails.
2. **Q: How do you prevent Prompt Injection in a customer-facing claims intake API?**
   - *Key points:* Defense-in-depth—separate `system` vs `user` roles, delimit untrusted input (`<claim_message>`), cap input length (`@Size`), and **never give the LLM direct authority to approve payouts**; deterministic Java/Rules Engine owns financial and compliance decisions.
3. **Q: Why didn't you use an LLM for fraud scoring or hard threshold checks?**
   - *Key points:* Right tool for the job—LLMs excel at unstructured text extraction/summarization, deterministic Java/Drools enforces 100% auditable legal/SLA rules, and tabular Classic ML (`XGBoost`) outperforms LLMs on 50,000 statistical fraud patterns at <10ms latency.

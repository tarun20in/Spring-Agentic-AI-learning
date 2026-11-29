# Architecture Design Document (ADD) — ARB Review Package
**System:** Enterprise Insurance AI Claims & Policy Intelligence Platform  
**Review Forum:** Architecture Review Board (ARB), InfoSec, Cloud & Data Governance  
**Tech Stack:** Java 17/21, Spring Boot 3.5+, Spring AI 1.0+, PostgreSQL 17 + `pgvector`, OpenTelemetry / Micrometer  

---

## 1. End-to-End Target Reference Architecture

```mermaid
flowchart LR
    Client["Web / Adjuster Portal / FNOL Channel"] --> APIGW["API Gateway\n(OAuth2 / Rate Limit / PII Masking)"]
    APIGW --> IntakeSvc["Claim Intake Service\n(Spring Boot + Spring AI)"]
    APIGW --> RagSvc["Policy RAG Service\n(Spring Boot + Spring AI)"]
    APIGW --> AgentSvc["Claims Agent Service\n(Spring Boot + @Tool)"]

    IntakeSvc --> Rules["Deterministic Java\nValidation & Triage\n(or Drools)"]
    RagSvc --> PG[("PostgreSQL + pgvector\nHNSW Index\npolicyId Metadata Filter")]
    AgentSvc --> CoreDB[("Core Policy & Claims\nTransactional Systems\n(Read-Only / Audited)")]

    IntakeSvc --> LLMGW["Enterprise LLM Gateway\n(Azure OpenAI / Bedrock / vLLM\nZero Data Retention)"]
    RagSvc --> LLMGW
    AgentSvc --> LLMGW

    Ingest["Offline Policy Ingestion\n(Batch / Kafka + PDFBox\n+ TokenTextSplitter)"] --> LLMGW
    Ingest --> PG

    IntakeSvc -.-> Obs["Observability & FinOps\n(Micrometer + OpenTelemetry\nToken Cost / Latency / Audit)"]
    RagSvc -.-> Obs
    AgentSvc -.-> Obs
```

---

## 2. The 3-Bucket Decision Framework (Right Tool for the Job)
A core ARB question is *"Why not put everything in an LLM or everything in Java?"* We enforce strict separation:

| Problem Category | Examples | Technology Choice | Rationale |
|---|---|---|---|
| **Hard Legal / SLA Guardrails** *(~20–200 rules)* | Policy regex, ISO date check, bodily injury escalation, `> ₹100k` threshold | **Deterministic Java / Drools** | Must be 100% repeatable, unit-testable, and legally auditable |
| **Unstructured Policy Wordings** *(50,000+ pages)* | Coverage clauses, exclusions, waiting periods, endorsements | **GenAI + RAG (`pgvector`)** | Written in prose; changes frequently; requires page-level citations |
| **Statistical Pattern Recognition** *(50,000+ signals)* | Claims fraud probability, underwriting risk pricing | **Classic ML (`XGBoost` + `SHAP`)** | Tabular ML beats LLMs on structured rows at `<10ms` with regulator-ready SHAP attributions |

---

## 3. Architecture Decision Records (ADRs)

### ADR-001: Spring AI over LangChain4j for Core Microservices
- **Decision:** Standardize on **Spring AI** across standard Spring Boot microservices.
- **Rationale:** Native auto-configuration, portable `ChatClient` / `VectorStore` / `EmbeddingModel` abstractions ("JDBC for LLMs"), out-of-the-box Micrometer/OpenTelemetry metrics, and alignment with existing Java engineering skills.
- **Boundary:** Never mix Spring AI and LangChain4j inside the same microservice. Only consider LangChain4j in an isolated orchestration service if complex cyclic multi-agent graphs become required.

### ADR-002: RAG over Model Fine-Tuning for Policy Intelligence
- **Decision:** Use **Retrieval-Augmented Generation (RAG)** rather than fine-tuning LLMs on policy PDFs.
- **Rationale:** Policy wordings change yearly and vary per customer/endorsement. RAG enables instant updates (idempotent `DELETE` + re-ingest per `policyId`), auditable section/page citations, and strict per-policy tenant isolation—none of which fine-tuning can guarantee.

### ADR-003: PostgreSQL `pgvector` (HNSW) as Initial Enterprise Vector Store
- **Decision:** Use **PostgreSQL 17 + `pgvector`** (`vector(768)`, `COSINE_DISTANCE`, `HNSW` index) rather than onboarding a net-new standalone vector database (Pinecone/Milvus/Qdrant) for Phase 1–2.
- **Rationale:** Zero new database vendor to govern, back up, or secure; native SQL metadata filtering (`WHERE metadata->>'policyId' = ?`); ACID transactional consistency; scales cleanly to millions of chunks. Schema managed via **Flyway/Liquibase** in production (`initialize-schema: false`).
- **Exit Trigger:** Re-evaluate a dedicated vector DB only if corpus exceeds ~50M+ vectors or requires sub-10ms multi-region vector replication.

### ADR-004: Provider-Portable OpenAI-Compatible Inference Contract
- **Decision:** Target the standard OpenAI-compatible REST protocol via Spring AI.
- **Rationale:** Developers run 100% locally at `$0` cost (LM Studio / Ollama), while UAT/Production swap via `application.yml` to **Azure OpenAI, AWS Bedrock, or private VPC-hosted vLLM** with zero Java code changes.

---

## 4. Security, InfoSec & AI Governance Controls

| Threat / Compliance Risk | Implemented Control |
|---|---|
| **Cross-Tenant / Cross-Policy Data Leakage** | Mandatory `policyId` metadata tag at ingestion + mandatory `FilterExpression` (`policyId == ?`) at query time + zero-match pre-check returning `NOT_FOUND_IN_POLICY` |
| **Filter Expression Injection** | Strict controller `@Pattern(regexp = "^[A-Z0-9-]{3,30}$")` allowlist on `policyId` before building any filter |
| **Prompt Injection** | Separated `defaultSystem()` vs. `user()` roles, XML input delimiters (`<claim_message>`), input length cap (`@Size(max = 4000)`), and **zero direct payout authority** for the LLM |
| **Hallucinated Coverage / Limits** | `temperature: 0.0`, `similarityThreshold` cutoff (`0.55–0.65`), strict grounding prompt, structured JSON schema via `BeanOutputConverter` (`.entity(...)`), and mandatory section/page citation fields |
| **PII Leakage to External LLMs** | Production deployment restricted to private enterprise endpoints (Zero Data Retention) + pre-LLM PII redaction layer (mask SSN/Aadhaar/PAN/account numbers before prompt dispatch) |
| **Unauthorized Tool Execution (`@Tool`)** | Read-only tools separated from write tools; all write tools enforce deterministic Java business limits (auto-approve cap `<= ₹50k`, active-policy check) + immutable audit logging |

---

## 5. Non-Functional Requirements (NFRs), FinOps & Operations
- **Latency SLAs (Target):**
  - Input validation / Zero-match short-circuit: `< 50 ms`
  - Vector retrieval (`pgvector` HNSW): `< 80 ms` (P95)
  - Full LLM extraction / Grounded RAG generation: `< 2.5 s` (P95)
- **Resilience & Fallbacks:**
  - Strict HTTP timeouts + Resilience4j circuit breakers around LLM calls.
  - On LLM failure/timeout, `GlobalExceptionHandler` returns `HTTP 503` (`AI_EXTRACTION_FAILED`) and routes the claim cleanly to the manual intake queue—zero dropped claims.
- **FinOps / Cost Controls:**
  - Track `prompt_tokens`, `completion_tokens`, and `finish_reason` via Micrometer / OpenTelemetry per endpoint and business unit.
  - Enforce `@Size` input caps, `topK = 3–4` retrieval bounds, semantic caching (Redis) for repeated policy FAQs, and tiered model routing (small fast models for extraction; frontier models only for complex multi-clause disputes).

---

## 6. ARB Q&A Preparation (Likely Board Questions)
1. **Q: What happens if the LLM hallucinates a higher payout or approves a fraudulent claim?**
   - *A:* Impossible by architecture. The LLM has zero write authority to approve payouts—it only outputs a structured DTO or citation. Deterministic Java rules (and human adjusters above thresholds) own all approvals.
2. **Q: How do we keep policy embeddings in sync when underwriting updates a policy PDF?**
   - *A:* Event-driven idempotent ingestion: policy publish events trigger `DELETE FROM vector_store WHERE metadata->>'policyId' = ?` followed by batched re-embedding and insertion inside a controlled pipeline.
3. **Q: Why not use a single frontier LLM for fraud detection too?**
   - *A:* LLMs are slow (seconds), expensive, and weak on 50,000-row tabular statistical correlations. Classic ML (`XGBoost`) runs in `<10ms` with regulator-auditable `SHAP` feature attributions.
4. **Q: What is our lock-in risk if we pick Azure OpenAI today and switch to AWS Bedrock or private vLLM next year?**
   - *A:* Near zero. Application services depend strictly on Spring AI's `ChatClient` and `VectorStore` interfaces with zero vendor SDK imports.
5. **Q: How do we test and prevent regressions when prompts or models change?**
   - *A:* Deterministic Java validation/triage is 100% JUnit-tested; LLM extraction and RAG citation accuracy are evaluated against a versioned **Golden Evaluation Dataset** (50–100 curated real insurance cases) in CI before promoting any prompt or model upgrade.

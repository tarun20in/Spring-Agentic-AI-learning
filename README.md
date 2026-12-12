# AI/ML Learning Lab — Java Architect Transition

Hands-on 4-week local AI/ML engineering lab tailored for an Enterprise Java Architect (Insurance domain), running **100% locally with zero cloud cost**.

## Prerequisites (To Run on Any Machine)
- **Java 17+** & **Maven 3.9+**
- **Docker Desktop** (for `pgvector` in Week 2+)
- **LM Studio** running Local Server on `http://127.0.0.1:1234` with:
  - Chat LLM: `qwen2.5-vl-7b-instruct` (GGUF `Q4_K_M`)
  - Embedding Model (Week 2+): `text-embedding-nomic-embed-text-v1.5` (GGUF)

## Modules
| Folder | Topic | Status |
|---|---|---|
| `week-1-claim-extractor/` | Spring Boot 3.5 + Spring AI 1.0 + LM Studio: Structured `ClaimIntakeDto` extraction, prompt-injection guardrails, deterministic Java triage & JUnit tests | Completed (see `WEEK-1-NOTES.md` & `docs/week1-steps-1-to-5-architecture.jpg`) |
| `week-2-policy-rag/` | Enterprise RAG over Insurance Policies (`.txt` + 40-page `.pdf`) with Docker PostgreSQL (`pgvector`), `QuestionAnswerAdvisor` & `policyId` metadata isolation | Completed (see `WEEK-2-NOTES.md` & `docs/week2-steps-1-to-5-architecture.jpg`) |
| `week-3-claims-agent/` | Spring AI Tool Calling (`@Tool`), Read/Write segregation, Human-in-the-Loop payout guardrails, `ChatMemory`, `/audit` trail & live **MCP Server (`/sse`)** | Completed (see `WEEK-3-NOTES.md` & `docs/week3-steps-1-to-5-architecture.jpg`) |
| `week-4-governance-and-ml/` | Pre-LLM PII Masking, Actuator/Micrometer `gen_ai` FinOps metrics, Golden Dataset CI Eval, & Hybrid **Java (`:8083`) → Python `XGBoost + SHAP` (`:8000`)** Fraud Scoring | Completed (see `WEEK-4-NOTES.md` & `docs/week4-steps-1-to-5-architecture.jpg`) |
| `week-5-azure-rag/` | Cloud RAG on Microsoft Azure (**Azure OpenAI** `gpt-4.1-mini` + `text-embedding-ada-002` + **Azure AI Search**) using 200K-policy `productWordingId` normalization | Completed (see `WEEK-5-NOTES.md` & `docs/week5-steps-1-to-5-architecture.jpg`) |
| `enterprise-docs/` | Management Executive Proposal, ARB Architecture Design Document (ADRs, Security, FinOps), & Example-Mode Interview Scenarios (`03-INTERVIEW-SCENARIOS-EXAMPLE-MODE.md`) | Completed |

## Quick Start
### Week 1
```powershell
cd week-1-claim-extractor
mvn test
mvn spring-boot:run
```

### Week 2 (Start pgvector)
```powershell
cd week-2-policy-rag
docker compose up -d
```

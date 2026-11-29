# Week 2 Notebook: Enterprise RAG over Insurance Policies (Spring AI + LM Studio + pgvector)

## 1. What We Built
A production-patterned **Enterprise RAG** microservice (`week-2-policy-rag`, Spring Boot `3.5.0`, Java 17, Spring AI `1.0.0`) running **100% locally** on port `8081` against:
- **LM Studio (`http://127.0.0.1:1234`)** serving BOTH:
  - Chat LLM: `qwen2.5-vl-7b-instruct`
  - Embedding Model: `text-embedding-nomic-embed-text-v1.5` (`float[768]`)
- **Docker PostgreSQL 17 + `pgvector` (`localhost:5432`, DB: `insurance_rag`)** with HNSW cosine index.

### Two Separate Pipelines (Offline vs. Online)
```text
OFFLINE INGESTION (once per policy update):
  POL-AUTO-2026.txt + POL-HOME-2026.txt + 40-Page POL-HEALTH-2026.pdf
        │
        ▼  [PagePdfDocumentReader + policyId/page_number metadata]
  TokenTextSplitter (150 tokens, sentence-boundary safe)
        │
        ▼  [Idempotent DELETE by policyId + batched vectorStore.add()]
  LM Studio (/v1/embeddings -> float[768]) ──► Postgres vector_store (124 chunks)

ONLINE QUERY (real-time customer question):
  POST /api/v1/rag/ask { policyId, question }
        │
        ▼  [@Pattern policyId validation -> prevents filter injection]
  1. RETRIEVE: pgvector HNSW Cosine Search (topK=4, minScore=0.55, policyId == '...')
        │      (Zero-match pre-check short-circuits to NOT_FOUND_IN_POLICY)
        ▼
  2. AUGMENT: QuestionAnswerAdvisor injects top matching clauses into prompt
        │
        ▼
  3. GENERATE: Qwen 2.5 + strict grounding System Prompt + .entity(CoverageAssessmentDto.class)
        │
        ▼
  Typed JSON: { verdict, policyId, citedSection, citedPage, deductibleOrLimit, explanation }
```

### Endpoints
| Method & Path | Purpose |
|---|---|
| `GET /api/v1/rag/health` | Step 2 smoke test (`PgVectorStore`, `768`-dim embedding check, row count) |
| `POST /api/v1/rag/ingest` | Step 3 idempotent ingestion of Auto `.txt`, Home `.txt`, and 40-page Health `.pdf` (124 chunks) |
| `GET /api/v1/rag/search?query=...&policyId=...&topK=3&minScore=0.5` | Step 4 pure semantic vector search (zero Chat LLM calls) |
| `POST /api/v1/rag/ask` | Step 5 full grounded RAG returning citation-backed `CoverageAssessmentDto` |

---

## 2. Core Concepts Learned (Java Architect Translation)
- **Embeddings (`float[768]`):** A specialist model (`nomic-embed-text-v1.5`) turns text meaning into a 768-number GPS coordinate so *"C-section"* matches *"cesarean section"* even when SQL `LIKE` returns 0 rows.
- **`pgvector` + HNSW Index:** Normal PostgreSQL with a `vector(768)` column and an **HNSW** index (like B-Tree, but for nearest-neighbor cosine similarity). In production, set `initialize-schema: false` and manage `vector_store` via Flyway/Liquibase.
- **Chunking (`PagePdfDocumentReader` + `TokenTextSplitter`):**
  - Splits our 40-page PDF into **114 chunks** (~2–3 per page) at clean sentence boundaries while automatically copying `policyId` and `page_number` metadata onto every child chunk.
  - *Too big* = blurry vectors; *too small* = loses exclusions; sweet spot for policies = **200–500 tokens** aligned to sections/clauses.
- **`topK` vs. `minScore` (SQL Analogy):**
  - `topK` = `LIMIT K` (max chunks sent to LLM; sweet spot `3–5`).
  - `minScore` (`similarityThreshold`) = `WHERE similarity >= minScore` (drops irrelevant matches so weak chunks don't cause hallucinations).
- **Explicit 3-Step RAG vs. `QuestionAnswerAdvisor`:**
  - **Explicit (`vectorStore.similaritySearch` → `Collectors.joining` → `chatClient.prompt`):** Zero magic, 1 DB query, easy to log exact pages & short-circuit on 0 matches.
  - **`QuestionAnswerAdvisor`:** Official Spring AI AOP-style interceptor that automates Retrieve + Augment; use `QuestionAnswerAdvisor.FILTER_EXPRESSION` per request for strict tenant/policy isolation.

---

## 3. How to Run & Test Locally
```powershell
# 1. Start Docker PostgreSQL + pgvector
cd "c:\work\AI-ML learn -tarun\week-2-policy-rag"
docker compose up -d

# 2. Ensure LM Studio (:1234) has BOTH qwen2.5-vl-7b-instruct & text-embedding-nomic-embed-text-v1.5 loaded

# 3. Start Spring Boot on port 8081
mvn spring-boot:run

# 4. Ingest all 3 policies (including 40-page Health PDF -> 124 chunks)
Invoke-RestMethod -Uri "http://localhost:8081/api/v1/rag/ingest" -Method Post

# 5. Ask a grounded coverage question
$body = @{ policyId = "POL-HEALTH-2026"; question = "My wife is having a C-section delivery next month. Are we covered and how much?" } | ConvertTo-Json
Invoke-RestMethod -Uri "http://localhost:8081/api/v1/rag/ask" -Method Post -ContentType "application/json" -Body $body | ConvertTo-Json -Depth 4
```

---

## 4. Week 2 Architect Interview Checkpoint
1. **Q: Why use RAG instead of Fine-Tuning for insurance policy Q&A?**
   - *Key points:* Policies change frequently and vary by customer/endorsement. RAG updates instantly (delete + re-ingest chunks for that `policyId`), gives auditable page/section citations, and guarantees tenant isolation via metadata filters. Fine-tuning bakes static knowledge into weights, is expensive, cannot easily "unlearn" expired policies, and cannot enforce per-user RBAC.
2. **Q: How do you prevent Customer A's policy clauses from leaking into Customer B's RAG answer?**
   - *Key points:* Tag every chunk at ingestion with immutable `policyId` / `tenantId` metadata, enforce a mandatory metadata filter (`FilterExpressionBuilder` / `FILTER_EXPRESSION`) on every vector query, validate `policyId` with a strict allowlist regex (preventing filter injection), and short-circuit to `NOT_FOUND_IN_POLICY` when 0 chunks pass `similarityThreshold`.
3. **Q: Why is `pgvector` often a better starting point than a standalone vector DB (Pinecone/Milvus) for an enterprise Java shop?**
   - *Key points:* Zero new infrastructure to govern/back up, ACID transactions alongside relational policy/claims tables, native SQL metadata filtering, and HNSW indexing easily handles millions of chunks. Only migrate to a dedicated vector DB when you hit tens/hundreds of millions of vectors or ultra-low-latency multi-region scale.

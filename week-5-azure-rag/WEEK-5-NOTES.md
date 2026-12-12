# Week 5 Cloud Lab Notebook: Enterprise RAG on Azure (Azure OpenAI + Azure AI Search)

## 1. What We Built
A cloud-native **Spring Boot (`3.5.0`, Java 17) + Spring AI (`1.0.0`)** microservice (`week-5-azure-rag`, port `8084`) proving **Zero Vendor Lock-In** by running the exact same RAG architecture from Week 2 on enterprise Azure services:

```text
POST /api/v1/azure/ask { policyId: "POL-HEALTH-99", question: "..." }
        │
        ▼
[1. CustomerPolicyLookupService] ──► <2 ms relational DB lookup (200K-Policy Pattern!):
        │                            POL-HEALTH-99 -> productWordingId = HEALTH_FAMILY_2026
        │                            personal status = ACTIVE, deductible = 0, sumInsured = 1,500,000
        ▼
[2. Azure AI Search]             ──► Index: insurance-wordings-index (1536-dim HNSW + BM25)
        │                            Filter: productWordingId == 'HEALTH_FAMILY_2026'
        │                            (Zero-match short-circuit -> NOT_FOUND_IN_POLICY, $0 chat tokens)
        ▼
[3. Azure OpenAI (gpt-4.1-mini)] ──► Grounded system prompt + retrieved excerpts + personal DB limits
        │                            (LAPSED status deterministically enforces NOT_COVERED)
        ▼
AzureCoverageAnswerDto           ──► { verdict, policyId, productWordingId, citedSection, citedPage, ... }
```

---

## 2. Local (Week 2) vs. Cloud (Week 5) — Zero Vendor Lock-In Proof
| Layer | Week 2 (Local Docker / LM Studio) | Week 5 (Microsoft Azure Cloud) | Java Code Impact |
|---|---|---|---|
| **Chat LLM** | `qwen2.5-vl-7b-instruct` (LM Studio `:1234`) | **Azure OpenAI `gpt-4.1-mini`** (`aoai-tarun-learn`) | **Zero change** (`ChatClient`) |
| **Embeddings** | `nomic-embed-text-v1.5` (`768` dims) | **Azure OpenAI `text-embedding-ada-002`** (`1536` dims) | **Zero change** (`EmbeddingModel`) |
| **Vector DB** | Docker PostgreSQL 17 + `pgvector` | **Azure AI Search** (`aisearch-tarun-learn`, Free tier) | **Zero change** (`VectorStore`) |
| **Config & Starters** | `spring-ai-starter-model-openai` + `pgvector` | `spring-ai-starter-model-azure-openai` + `vector-store-azure` | Swapped in `pom.xml` + `application.yml` only |

---

## 3. Four Real-World Cloud Engineering Lessons Learned
1. **200K-Policy Normalization (`productWordingId`):** Never duplicate 200,000 identical retail policy PDFs into your vector DB. Index only the shared product wordings (`AUTO_PLATINUM_2026`, `HOME_GOLD_2026`, `HEALTH_FAMILY_2026` = **90 chunks / 1.14 MB total!**) and join personal `deductible`, `sumInsured`, and `ACTIVE`/`LAPSED` status from your relational Policy DB at runtime.
2. **Explicit Filterable Metadata Schema ([AzureVectorStoreConfig.java](file:///c:/work/AI-ML%20learn%20-tarun/week-5-azure-rag/src/main/java/com/insurance/azure/config/AzureVectorStoreConfig.java)):** Unlike Postgres JSONB, Azure AI Search requires filterable fields (`productWordingId`, `policyType`, `page_number`) to be declared at index creation. Returning the concrete `AzureVectorStore` bean type ensures Spring Boot's `@ConditionalOnMissingBean` backs off cleanly with zero duplicate-bean conflict.
3. **Deterministic Chunk IDs for Idempotent Upserts:** Assigning `productWordingId + "-chunk-" + index` (e.g., `HEALTH_FAMILY_2026-chunk-0`) lets Azure AI Search overwrite/upsert cleanly on re-ingestion with zero duplicate chunks.
4. **Strict Secret Hygiene:** Endpoints can default in `application.yml`, while `${AZURE_OPENAI_KEY}` and `${AZURE_SEARCH_KEY}` are injected solely from environment variables (or Azure Key Vault / Managed Identity in production)—never committed to Git.

---

## 4. Azure Portal Cleanup Steps (Stop Any Ongoing Charges!)
When you finish testing:
1. Open **Azure Portal → Resource groups → `rg-ai-learn-tarun`**.
2. Click **Delete resource group**, type `rg-ai-learn-tarun`, and click **Delete**.
   - This deletes **both** `aoai-tarun-learn` and `aisearch-tarun-learn` in one click.
3. *(Optional)* In Azure Portal, search **Azure OpenAI → Manage deleted resources** and **Purge** `aoai-tarun-learn` if you want to immediately free the soft-deleted name.
4. Check **Cost Management + Billing → Cost analysis** after a few hours to confirm near-zero lab spend (`< $0.05`).

# Week 4 Notebook: Governance, Observability, Golden Eval & Classic ML (`XGBoost` + `SHAP`)

## 1. What We Built
A **Hybrid Enterprise AI + Classic ML Governance Platform** combining **Java Spring Boot (`:8083`)** and **Python FastAPI (`:8000`)** running 100% locally:

```text
1) GEN-AI GOVERNANCE PATH (Unstructured Text):
   Customer Message (with PAN/Aadhaar/Email/Phone)
        │
        ▼
   [PiiMaskingService]         ──► Redacts PII BEFORE leaving JVM + increments insurance.pii.redactions.total
        │
        ▼
   [GovernedClaimService]      ──► Sends ONLY masked text to LM Studio (:1234)
        │                          Records gen_ai.client.token.usage & insurance.ai.governed.latency
        ▼
   /actuator/metrics           ──► Prometheus / Grafana / OpenTelemetry ready

2) CI/CD QUALITY GATE:
   mvn test -> GoldenPiiEvaluationTest (golden-pii-eval.json) -> 6/6 (100% Recall, 0% False Positives)

3) CLASSIC ML PATH (Structured Tabular Fraud Scoring — <10 ms!):
   POST /api/v1/governance/score-fraud (Java :8083)
        │
        ▼  [Spring RestClient + Micrometer insurance.ml.fraud.latency]
   POST /predict-fraud (Python FastAPI :8000)
        │
        ▼  [XGBClassifier (ROC-AUC 0.9771, Recall 90%) + SHAP TreeExplainer]
   { fraudProbability: 0.9996, riskTier: HIGH_SIU_REFERRAL, inferenceMs: 9.71, topShapReasons: [...] }
```

---

## 2. Core Concepts Learned (Java Architect Translation)
- **Pre-LLM PII Masking:** Sensitive fields (PAN, Aadhaar, SSN, Card, Email, Phone) are redacted deterministically inside Java *before* any prompt leaves your VPC.
- **Built-In Spring AI Observability (`/actuator/metrics/gen_ai.client.token.usage`):** Adding `spring-boot-starter-actuator` automatically exports OpenTelemetry-standard `input`/`output`/`total` token counters tagged by `gen_ai.request.model` — zero boilerplate for AI FinOps!
- **Golden Dataset Evaluation (`golden-pii-eval.json`):** Versioned JSON test suite in Git that runs on every `mvn test` build to catch PII leaks or over-redaction (false positives on `POL-88412`, dates, INR amounts) before deployment.
- **Classic ML (`XGBoost`) vs. LLMs:**
  - Trained on 2,500 tabular auto claims (`14.1%` fraud rate) in ~1 second; achieved **90.0% Recall**, **70.0% Precision**, and **0.9771 ROC-AUC** on 500 unseen claims.
  - **Precision vs. Recall in Insurance:** Missing a real fraud claim (False Negative) costs ₹200k–₹500k; flagging a legit claim for a 5-min SIU check (False Positive) costs ~₹500. Always optimize **Recall** via `scale_pos_weight` and threshold tuning!
- **Regulator-Ready Explainability (`SHAP`):** Insurance regulators forbid "black-box" denials. `shap.TreeExplainer` explains *why* a single claim scored `99.96%` (`policy_age_days=5 -> +1.614`, `prior_claims_count=3 -> +1.566`, `high_risk_garage=1 -> +1.480`) in **<10 ms**.

---

## 3. Principal Architect Deep-Dive: Hybrid Search, Reranking & Semantic Caching
- **Hybrid Search (Fixing Pure Vector Search Blind Spots):**
  - Pure vector search (Week 2) excels at meaning (*"C-section"* → *"cesarean section"*), but can miss exact alphanumeric codes like endorsement **`END-409B`** or policy form **`ISO-HO3`**.
  - **Production Pattern:** Combine **BM25 / Postgres Full-Text (`tsvector`)** + **`pgvector` Cosine Similarity** (Reciprocal Rank Fusion), then pass the top 15 candidates through a lightweight **Cross-Encoder Reranker** (e.g., BGE-Reranker / Cohere Rerank) to pick the sharpest Top 3 for the LLM!
- **Redis Semantic Caching (40–60% AI FinOps Savings):**
  - Before calling the Chat LLM, embed the user's question and check **Redis Vector Cache** (`similarity >= 0.95` within the same `policyId`!).
  - If 500 customers ask *"Is C-section covered?"* in slightly different words, Redis serves the verified grounded answer in **10 ms for $0**.

---

## 4. How to Run Locally
```powershell
# 1. Run Python XGBoost training + FastAPI (:8000)
cd "c:\work\AI-ML learn -tarun\week-4-governance-and-ml\python-fraud-ml"
.\.venv\Scripts\python.exe train_fraud_model.py
.\.venv\Scripts\uvicorn.exe fraud_api:app --host 127.0.0.1 --port 8000

# 2. In a second terminal: run Golden Eval + Spring Boot (:8083)
cd "c:\work\AI-ML learn -tarun\week-4-governance-and-ml\java-governance-service"
mvn test
mvn spring-boot:run
```

---

## 5. Final AI Architect Interview Drills (Your 2-Minute Elevator Pitch)
1. **Your Narrative:** *"With 16 years as a Java Insurance Architect, I architect hybrid enterprise AI platforms using Spring Boot & Spring AI: deterministic Java/Drools enforces non-negotiable regulatory & financial guardrails, LLMs + `pgvector` RAG handle unstructured claim intake & 40-page policy citations with `policyId` isolation, audited `@Tool` / MCP servers connect to live core systems with Human-in-the-Loop limits, and Classic ML (`XGBoost` + `SHAP`) scores tabular fraud in <10 ms."*
2. **Failure Mode Drill — What if the LLM times out or hallucinates?**
   - Circuit breaker (`HTTP 503`) routes claims to manual intake; `temperature: 0.0` + `BeanOutputConverter` + deterministic Java validation + zero-match RAG short-circuit (`NOT_FOUND_IN_POLICY`) prevent silent errors.
3. **Model Drift Drill — What happens 6 months after deploying `XGBoost` fraud scoring?**
   - Fraudsters adapt ("concept drift"). Monitor **PSI (Population Stability Index)** on input features and weekly SIU-confirmed Precision/Recall; trigger automated retraining pipelines in MLflow when drift crosses threshold.

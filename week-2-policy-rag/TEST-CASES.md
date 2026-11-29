# Week 2 — API Test Cases (`http://localhost:8081`)

Prerequisites:
1. Docker Postgres (`pgvector`) running:
   ```powershell
   cd week-2-policy-rag
   docker compose up -d
   ```
2. LM Studio Local Server running on `http://127.0.0.1:1234` with **both** `qwen2.5-vl-7b-instruct` and `text-embedding-nomic-embed-text-v1.5` loaded.
3. Start app:
   ```powershell
   mvn spring-boot:run
   ```

---

## 1. Raw LM Studio Embedding Check (`POST http://127.0.0.1:1234/v1/embeddings`)
```json
{
  "model": "text-embedding-nomic-embed-text-v1.5",
  "input": "A fallen oak branch smashed my car windshield."
}
```
*Expected:* `data[0].embedding` array of **768** floating-point numbers.

## 2. RAG Health Check (`GET http://localhost:8081/api/v1/rag/health`)
*Expected:* `status: "UP"`, `vectorStoreType: "PgVectorStore"`, `embeddingDimensions: 768`.

## 3. Ingest Policies — Auto `.txt`, Home `.txt`, 40-Page Health `.pdf` (`POST http://localhost:8081/api/v1/rag/ingest`)
*Expected:* `status: "INGESTED"`, `POL-AUTO-2026: 5`, `POL-HOME-2026: 5`, `POL-HEALTH-2026: 114`, `totalChunksInPostgres: 124`.

## 4. Pure Semantic Vector Search — Zero Chat LLM (`GET /api/v1/rag/search`)
- **40-Page Health PDF (C-section → cesarean section):**
  `GET http://localhost:8081/api/v1/rag/search?query=My+baby+is+being+born+next+month+how+much+does+C-section+cover&policyId=POL-HEALTH-2026&topK=2`
  *Expected:* Top match is **Page 13 of 40** (`Section 7A`), score `~0.73`.
- **Cross-Policy Isolation (`minScore=0.6`):**
  `GET http://localhost:8081/api/v1/rag/search?query=tree+branch+broke+my+car+windshield&policyId=POL-HOME-2026&minScore=0.6`
  *Expected:* `[]` (0 matches).

## 5. Grounded RAG Coverage Checks (`POST http://localhost:8081/api/v1/rag/ask`)

### 5a. Conditional Coverage (40-Page Health PDF — Waiting Period & Sub-Limit)
```json
{
  "policyId": "POL-HEALTH-2026",
  "question": "My wife is having a C-section delivery next month. Are we covered and how much?"
}
```
*Expected:* `verdict: "CONDITIONALLY_COVERED"`, `citedSection: "Section 7A: Maternity & Newborn Baby Coverage"`, `citedPage: "Page 13 of 40"`, INR 75,000 + 24-month waiting period.

### 5b. Permanent Exclusion (40-Page Health PDF)
```json
{
  "policyId": "POL-HEALTH-2026",
  "question": "Does my policy cover routine root canal dental treatment or braces?"
}
```
*Expected:* `verdict: "NOT_COVERED"`, `citedSection: "Section 19A: Permanent Exclusions - Cosmetic, Dental & Vision"`, `citedPage: "Page 37 of 40"`.

### 5c. Waiting Period Check (40-Page Health PDF)
```json
{
  "policyId": "POL-HEALTH-2026",
  "question": "How long is the waiting period for cataract surgery?"
}
```
*Expected:* `verdict: "CONDITIONALLY_COVERED"`, cites **Section 17A (Page 33 of 40)**, 24-month waiting period.

### 5d. Auto Policy Coverage (`POL-AUTO-2026`)
```json
{
  "policyId": "POL-AUTO-2026",
  "question": "A storm knocked a tree branch onto my windshield. Am I covered and what is my deductible?"
}
```
*Expected:* Cites **Section 1 (Comprehensive Coverage)**, INR 5,000 deductible.

### 5e. Cross-Policy Tenant Isolation (No Leakage from `POL-HOME-2026`)
```json
{
  "policyId": "POL-AUTO-2026",
  "question": "My kitchen pipe burst and ruined my wooden cabinets. Am I covered?"
}
```
*Expected:* `verdict: "NOT_FOUND_IN_POLICY"`.

### 5f. Filter-Injection Security Check (`@Pattern` Validation)
```json
{
  "policyId": "POL-AUTO-2026' OR '1'=='1",
  "question": "Is kitchen pipe covered?"
}
```
*Expected:* **HTTP `400 Bad Request`** — blocked at controller before touching Postgres or LM Studio.

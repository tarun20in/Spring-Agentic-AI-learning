# Week 5 — Azure Cloud API Test Cases (`http://localhost:8084`)

Prerequisites:
1. Set your keys locally in PowerShell (never commit keys to Git):
   ```powershell
   $env:AZURE_OPENAI_KEY = "<your-aoai-key-1>"
   $env:AZURE_SEARCH_KEY = "<your-ai-search-primary-admin-key>"
   cd week-5-azure-rag
   mvn spring-boot:run
   ```

---

## 1. Azure Connectivity Health Check (`GET http://localhost:8084/api/v1/azure/health`)
*Expected:* `status: "UP"`, `vectorStoreType: "AzureVectorStore"`, `embeddingDimensions: 1536`, `chatModelReply: "Azure Ready"`.

## 2. Normalized Policy Ingestion (`POST http://localhost:8084/api/v1/azure/ingest`)
*Expected:* Uploads `AUTO_PLATINUM_2026`, `HOME_GOLD_2026`, and 40-page `HEALTH_FAMILY_2026` (`90` documents total, `1.14 MB`) into Azure AI Search index `insurance-wordings-index`.

## 3. Raw Azure AI Search (`GET http://localhost:8084/api/v1/azure/search`)
```text
GET http://localhost:8084/api/v1/azure/search?query=My%20baby%20is%20being%20born%20next%20month%20how%20much%20does%20C-section%20cover&productWordingId=HEALTH_FAMILY_2026&topK=2
```
*Expected:* Returns Page 13 chunks (`Section 7A: Maternity & Newborn Baby Coverage`) from `HEALTH_FAMILY_2026`.

## 4. Grounded Cloud RAG (`POST http://localhost:8084/api/v1/azure/ask`)

### 4a. 40-Page Health PDF — C-Section (`POL-HEALTH-99` -> `HEALTH_FAMILY_2026`)
```json
{
  "policyId": "POL-HEALTH-99",
  "question": "My wife is having a C-section delivery next month. Are we covered and how much?"
}
```
*Expected:* `verdict: "CONDITIONALLY_COVERED"`, cites **Section 7A**, **Page 13**, `INR 75,000` after `24-month` waiting period.

### 4b. Auto Policy Storm Damage (`POL-88412` -> `AUTO_PLATINUM_2026`)
```json
{
  "policyId": "POL-88412",
  "question": "A storm knocked a tree branch onto my windshield. Am I covered and what is my deductible?"
}
```
*Expected:* `verdict: "CONDITIONALLY_COVERED"`, cites **Section 1**, customer deductible `INR 5,000`.

### 4c. Cross-Wording Isolation Check (`POL-88412` Auto Policy asked about Home Pipe)
```json
{
  "policyId": "POL-88412",
  "question": "My kitchen pipe burst and ruined my wooden cabinets. Am I covered?"
}
```
*Expected:* `verdict: "NOT_FOUND_IN_POLICY"` — zero leakage from `HOME_GOLD_2026`.

### 4d. Lapsed Policy Guardrail (`POL-99100` -> `AUTO_PLATINUM_2026`, `status: LAPSED`)
```json
{
  "policyId": "POL-99100",
  "question": "A storm tree branch shattered my windshield. Am I covered?"
}
```
*Expected:* `verdict: "NOT_COVERED"` — enforces Amit Verma's personal `LAPSED` status even though the shared wording covers falling objects.

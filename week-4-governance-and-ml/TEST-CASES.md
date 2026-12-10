# Week 4 — API Test Cases (`Java :8083` & `Python :8000`)

Prerequisites:
1. Start Python XGBoost + SHAP FastAPI on `:8000`:
   ```powershell
   cd week-4-governance-and-ml/python-fraud-ml
   .\.venv\Scripts\uvicorn.exe fraud_api:app --host 127.0.0.1 --port 8000
   ```
2. Ensure LM Studio (`:1234`) has `qwen2.5-7b-instruct` loaded.
3. Start Java Governance Service on `:8083`:
   ```powershell
   cd week-4-governance-and-ml/java-governance-service
   mvn spring-boot:run
   ```

---

## 1. PII-Masked Claim Summarization (`POST http://localhost:8083/api/v1/governance/summarize`)
```json
{
  "message": "Hi, I am Rajesh Sharma (PAN ABCDE1234F, Aadhaar 4512 8890 3311). Contact me at rajesh.sharma@example.com or 9876543210. My Honda City windshield cracked in a hailstorm on 2026-11-28, garage estimate 45000 INR."
}
```
*Expected:* `redactedPiiTypes: ["PAN", "AADHAAR", "EMAIL", "PHONE"]`, all 4 secrets replaced with `[REDACTED_*]` before LM Studio sees the prompt.

## 2. Micrometer Custom PII Counter (`GET http://localhost:8083/actuator/metrics/insurance.pii.redactions.total`)
*Expected:* `COUNT >= 4.0` tagged by `type: [PAN, AADHAAR, EMAIL, PHONE]`.

## 3. Spring AI Built-In Token Usage Metric (`GET http://localhost:8083/actuator/metrics/gen_ai.client.token.usage`)
*Expected:* Real input/output/total token counts tagged by `gen_ai.request.model: qwen2.5-7b-instruct`.

## 4. Hybrid Fraud Scoring — High-Risk Suspicious Claim (`POST http://localhost:8083/api/v1/governance/score-fraud`)
```json
{
  "policy_age_days": 5,
  "claim_amount_inr": 320000,
  "prior_claims_count": 3,
  "incident_hour": 2,
  "police_report_filed": 0,
  "high_risk_garage": 1,
  "vehicle_age_years": 8,
  "injury_claimed": 1
}
```
*Expected:* `fraudProbability ~ 0.999`, `riskTier: "HIGH_SIU_REFERRAL"`, `inferenceMs < 15`, top 4 SHAP reasons explaining why.

## 5. Hybrid Fraud Scoring — Low-Risk Legitimate Claim (`POST http://localhost:8083/api/v1/governance/score-fraud`)
```json
{
  "policy_age_days": 720,
  "claim_amount_inr": 35000,
  "prior_claims_count": 0,
  "incident_hour": 14,
  "police_report_filed": 1,
  "high_risk_garage": 0,
  "vehicle_age_years": 3,
  "injury_claimed": 0
}
```
*Expected:* `fraudProbability < 0.05`, `riskTier: "LOW_AUTO_CLEAR"`, `inferenceMs < 15`, negative SHAP impacts showing why risk is low.

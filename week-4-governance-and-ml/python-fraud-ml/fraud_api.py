"""
Week 4 — Step 5: Real-Time XGBoost + SHAP Fraud Scoring Microservice (FastAPI on port 8000).
Called by Spring Boot (java-governance-service on port 8083) for <10ms tabular ML inference
with regulator-ready SHAP feature attributions.
"""

from pathlib import Path
import time
import joblib
import numpy as np
import pandas as pd
import shap
from fastapi import FastAPI
from pydantic import BaseModel, Field

BASE_DIR = Path(__file__).parent
ARTIFACT = joblib.load(BASE_DIR / "fraud_xgb_model.joblib")
MODEL = ARTIFACT["model"]
FEATURES = ARTIFACT["features"]
EXPLAINER = shap.TreeExplainer(MODEL)

app = FastAPI(title="Insurance Fraud Scoring ML Service (XGBoost + SHAP)", version="1.0.0")


class FraudScoreRequest(BaseModel):
    policy_age_days: int = Field(..., ge=0)
    claim_amount_inr: float = Field(..., ge=0)
    prior_claims_count: int = Field(..., ge=0)
    incident_hour: int = Field(..., ge=0, le=23)
    police_report_filed: int = Field(..., ge=0, le=1)
    high_risk_garage: int = Field(..., ge=0, le=1)
    vehicle_age_years: int = Field(..., ge=0)
    injury_claimed: int = Field(..., ge=0, le=1)


@app.get("/health")
def health():
    return {"status": "UP", "model": "XGBClassifier", "explainer": "SHAP TreeExplainer"}


@app.post("/predict-fraud")
def predict_fraud(req: FraudScoreRequest):
    start = time.perf_counter()

    row = pd.DataFrame([req.model_dump()])[FEATURES]
    fraud_prob = float(MODEL.predict_proba(row)[0, 1])

    # Compute exact TreeSHAP attributions for this single claim
    shap_values = EXPLAINER.shap_values(row)
    if isinstance(shap_values, list):
        contributions = shap_values[1][0]
    else:
        contributions = shap_values[0]

    attributions = []
    for feat, val, contrib in zip(FEATURES, row.iloc[0].tolist(), contributions.tolist()):
        attributions.append(
            {
                "feature": feat,
                "value": val,
                "shapImpact": round(float(contrib), 4),
                "direction": "INCREASES_FRAUD_RISK" if contrib > 0 else "DECREASES_FRAUD_RISK",
            }
        )

    attributions.sort(key=lambda item: abs(item["shapImpact"]), reverse=True)

    if fraud_prob >= 0.70:
        risk_tier = "HIGH_SIU_REFERRAL"
    elif fraud_prob >= 0.35:
        risk_tier = "MEDIUM_MANUAL_REVIEW"
    else:
        risk_tier = "LOW_AUTO_CLEAR"

    latency_ms = round((time.perf_counter() - start) * 1000.0, 2)

    return {
        "fraudProbability": round(fraud_prob, 4),
        "riskTier": risk_tier,
        "inferenceMs": latency_ms,
        "topShapReasons": attributions[:4],
    }

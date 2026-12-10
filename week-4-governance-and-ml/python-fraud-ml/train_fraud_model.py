"""
Week 4 — Step 4: Classic Tabular ML (XGBoost) for Auto Insurance Fraud Detection.

Why Classic ML instead of an LLM here?
- 50,000+ subtle combinations of numeric/tabular features (policy age, claim amount,
  prior claims, night-time accident, high-risk garage, missing police report).
- Trains offline in ~1 second; serves predictions in <10 ms at near-zero cost.
"""

from pathlib import Path
import joblib
import numpy as np
import pandas as pd
from sklearn.metrics import (
    classification_report,
    confusion_matrix,
    precision_score,
    recall_score,
    roc_auc_score,
)
from sklearn.model_selection import train_test_split
from xgboost import XGBClassifier

FEATURES = [
    "policy_age_days",
    "claim_amount_inr",
    "prior_claims_count",
    "incident_hour",
    "police_report_filed",
    "high_risk_garage",
    "vehicle_age_years",
    "injury_claimed",
]


def generate_insurance_dataset(n_rows: int = 2500, seed: int = 42) -> pd.DataFrame:
    rng = np.random.default_rng(seed)

    policy_age_days = rng.integers(1, 1200, size=n_rows)
    claim_amount_inr = rng.integers(10_000, 450_000, size=n_rows)
    prior_claims_count = rng.choice([0, 1, 2, 3, 4], size=n_rows, p=[0.55, 0.25, 0.12, 0.05, 0.03])
    incident_hour = rng.integers(0, 24, size=n_rows)
    police_report_filed = rng.choice([0, 1], size=n_rows, p=[0.35, 0.65])
    high_risk_garage = rng.choice([0, 1], size=n_rows, p=[0.80, 0.20])
    vehicle_age_years = rng.integers(0, 15, size=n_rows)
    injury_claimed = rng.choice([0, 1], size=n_rows, p=[0.78, 0.22])

    # Realistic non-linear fraud risk signal (patterns impossible to hand-code as clean if-else!)
    night_flag = ((incident_hour <= 4) | (incident_hour >= 22)).astype(float)
    new_policy_flag = (policy_age_days < 30).astype(float)
    high_amount_flag = (claim_amount_inr > 180_000).astype(float)

    logit = (
        -3.2
        + 1.9 * new_policy_flag
        + 1.6 * high_risk_garage
        + 1.1 * high_amount_flag
        + 0.75 * prior_claims_count
        + 0.9 * night_flag
        - 1.1 * police_report_filed
        + 0.8 * (injury_claimed * (1 - police_report_filed))
        + 0.05 * vehicle_age_years
        + rng.normal(0, 0.55, size=n_rows)
    )
    prob = 1.0 / (1.0 + np.exp(-logit))
    is_fraud = (prob > 0.5).astype(int)

    return pd.DataFrame(
        {
            "policy_age_days": policy_age_days,
            "claim_amount_inr": claim_amount_inr,
            "prior_claims_count": prior_claims_count,
            "incident_hour": incident_hour,
            "police_report_filed": police_report_filed,
            "high_risk_garage": high_risk_garage,
            "vehicle_age_years": vehicle_age_years,
            "injury_claimed": injury_claimed,
            "is_fraud": is_fraud,
        }
    )


def main() -> None:
    base_dir = Path(__file__).parent
    df = generate_insurance_dataset()
    df.to_csv(base_dir / "claims_fraud_dataset.csv", index=False)

    X = df[FEATURES]
    y = df["is_fraud"]

    # Stratified 80/20 split preserves the exact fraud ratio in both train and test sets
    X_train, X_test, y_train, y_test = train_test_split(
        X, y, test_size=0.20, random_state=42, stratify=y
    )

    neg_count = int((y_train == 0).sum())
    pos_count = int((y_train == 1).sum())
    scale_pos_weight = neg_count / max(pos_count, 1)

    model = XGBClassifier(
        n_estimators=150,
        max_depth=4,
        learning_rate=0.08,
        subsample=0.85,
        colsample_bytree=0.85,
        scale_pos_weight=scale_pos_weight,
        eval_metric="logloss",
        random_state=42,
    )
    model.fit(X_train, y_train)

    y_prob = model.predict_proba(X_test)[:, 1]
    y_pred = (y_prob >= 0.50).astype(int)

    tn, fp, fn, tp = confusion_matrix(y_test, y_pred).ravel()
    precision = precision_score(y_test, y_pred)
    recall = recall_score(y_test, y_pred)
    roc_auc = roc_auc_score(y_test, y_prob)

    print("=== DATASET SUMMARY ===")
    print(f"Total rows: {len(df)} | Fraud rate: {y.mean() * 100:.1f}% | Train: {len(X_train)} | Test: {len(X_test)}")
    print("\n=== CONFUSION MATRIX (500 Unseen Test Claims) ===")
    print(f"True Negatives  (Legit -> Cleared):           {tn}")
    print(f"False Positives (Legit -> Flagged for SIU):   {fp}")
    print(f"False Negatives (FRAUD -> MISSED! Costly!):   {fn}")
    print(f"True Positives  (FRAUD -> CAUGHT!):           {tp}")
    print("\n=== ARCHITECT METRICS ===")
    print(f"Precision (of flagged claims, % truly fraud): {precision * 100:.1f}%")
    print(f"Recall    (of all real fraud, % caught):      {recall * 100:.1f}%")
    print(f"ROC-AUC   (overall ranking quality):          {roc_auc:.4f}")
    print("\n=== TOP FEATURE IMPORTANCE ===")
    importances = sorted(zip(FEATURES, model.feature_importances_), key=lambda x: x[1], reverse=True)
    for feat, score in importances:
        print(f"  {feat:<22s} : {score:.4f}")

    # Save compiled model artifact for Step 5 (SHAP + FastAPI -> Java integration)
    artifact = {"model": model, "features": FEATURES}
    joblib.dump(artifact, base_dir / "fraud_xgb_model.joblib")
    print(f"\nSaved trained model artifact to: {base_dir / 'fraud_xgb_model.joblib'}")


if __name__ == "__main__":
    main()

"""Evaluate a saved model against a freshly generated holdout set."""
from __future__ import annotations

import argparse
import json

import joblib
import numpy as np
from sklearn.metrics import (
    classification_report,
    confusion_matrix,
    roc_auc_score,
)

from app.config import FEATURE_ORDER
from training.generate_data import generate
from training.train import false_positive_rate


def main() -> None:
    parser = argparse.ArgumentParser(description="Evaluate saved fraud model")
    parser.add_argument("--rows", type=int, default=200_000)
    parser.add_argument("--seed", type=int, default=2024)
    parser.add_argument("--model", type=str, default="models/fraud_model.pkl")
    parser.add_argument("--scaler", type=str, default="models/scaler.pkl")
    args = parser.parse_args()

    df = generate(args.rows, seed=args.seed)
    X = df[FEATURE_ORDER].to_numpy(dtype=np.float64)
    y = df["is_fraud"].to_numpy(dtype=np.int64)

    clf = joblib.load(args.model)
    scaler = joblib.load(args.scaler)

    proba = clf.predict_proba(scaler.transform(X))[:, 1]
    pred = (proba >= 0.5).astype(int)

    report = {
        "auc_roc": float(roc_auc_score(y, proba)),
        "fpr": false_positive_rate(y, pred),
        "confusion_matrix": confusion_matrix(y, pred).tolist(),
        "classification_report": classification_report(y, pred, output_dict=True, zero_division=0),
    }
    print(json.dumps(report, indent=2))


if __name__ == "__main__":
    main()

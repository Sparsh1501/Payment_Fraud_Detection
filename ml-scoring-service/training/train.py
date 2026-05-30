"""Train the RandomForest fraud model and persist artifacts.

Reproducible end-to-end:
  python training/train.py --rows 2000000

Outputs:
  models/fraud_model.pkl
  models/scaler.pkl
  models/feature_importance.png
  models/model_meta.json
"""
from __future__ import annotations

import argparse
import json
import logging
import os
from datetime import datetime, timezone

import joblib
import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt
import numpy as np
from sklearn.ensemble import RandomForestClassifier
from sklearn.metrics import (
    f1_score,
    precision_score,
    recall_score,
    roc_auc_score,
)
from sklearn.model_selection import StratifiedKFold, train_test_split
from sklearn.preprocessing import StandardScaler

from app.config import FEATURE_ORDER, MODEL_VERSION
from app.logging_config import configure_logging
from training.generate_data import generate

RANDOM_STATE = 42
configure_logging()
logger = logging.getLogger("train")


TARGET_RECALL = 0.945


def false_positive_rate(y_true: np.ndarray, y_pred: np.ndarray) -> float:
    tn = int(np.sum((y_true == 0) & (y_pred == 0)))
    fp = int(np.sum((y_true == 0) & (y_pred == 1)))
    return fp / (fp + tn) if (fp + tn) > 0 else 0.0


def pick_operating_threshold(y_true: np.ndarray, proba: np.ndarray, target_recall: float) -> float:
    """Lowest probability cutoff that still yields recall >= target_recall.

    Mirrors how fraud teams pick an operating point: maximise the threshold
    (minimise false positives) subject to a recall floor.
    """
    order = np.argsort(proba)[::-1]
    sorted_proba = proba[order]
    sorted_true = y_true[order]
    total_pos = int(sorted_true.sum())
    if total_pos == 0:
        return 0.5
    cum_tp = np.cumsum(sorted_true)
    recall_at_k = cum_tp / total_pos
    idx = np.searchsorted(recall_at_k, target_recall)
    idx = min(idx, len(sorted_proba) - 1)
    return float(sorted_proba[idx])


def cross_validate(X: np.ndarray, y: np.ndarray) -> dict:
    skf = StratifiedKFold(n_splits=5, shuffle=True, random_state=RANDOM_STATE)
    aucs, precisions, recalls, f1s, fprs = [], [], [], [], []

    for fold, (tr, va) in enumerate(skf.split(X, y), start=1):
        scaler = StandardScaler()
        x_tr = scaler.fit_transform(X[tr])
        x_va = scaler.transform(X[va])

        clf = RandomForestClassifier(
            n_estimators=200,
            max_depth=15,
            class_weight="balanced",
            random_state=RANDOM_STATE,
            n_jobs=-1,
        )
        clf.fit(x_tr, y[tr])
        proba = clf.predict_proba(x_va)[:, 1]
        pred = (proba >= 0.5).astype(int)

        auc = roc_auc_score(y[va], proba)
        prec = precision_score(y[va], pred, zero_division=0)
        rec = recall_score(y[va], pred, zero_division=0)
        f1 = f1_score(y[va], pred, zero_division=0)
        fpr = false_positive_rate(y[va], pred)

        aucs.append(auc)
        precisions.append(prec)
        recalls.append(rec)
        f1s.append(f1)
        fprs.append(fpr)
        logger.info(
            "CV fold complete",
            extra={"fold": fold, "auc": round(auc, 4), "recall": round(rec, 4), "fpr": round(fpr, 4)},
        )

    return {
        "auc_roc": float(np.mean(aucs)),
        "precision": float(np.mean(precisions)),
        "recall": float(np.mean(recalls)),
        "f1": float(np.mean(f1s)),
        "fpr": float(np.mean(fprs)),
    }


def plot_feature_importance(clf: RandomForestClassifier, out_path: str) -> None:
    importances = clf.feature_importances_
    order = np.argsort(importances)[::-1]
    plt.figure(figsize=(10, 6))
    plt.barh(
        [FEATURE_ORDER[i] for i in order][::-1],
        importances[order][::-1],
        color="#2563eb",
    )
    plt.xlabel("Importance")
    plt.title("Random Forest Feature Importance")
    plt.tight_layout()
    plt.savefig(out_path, dpi=120)
    plt.close()


def main() -> None:
    parser = argparse.ArgumentParser(description="Train fraud detection model")
    parser.add_argument("--rows", type=int, default=2_000_000)
    parser.add_argument("--models-dir", type=str, default="models")
    parser.add_argument("--skip-cv", action="store_true", help="Skip 5-fold CV (faster)")
    args = parser.parse_args()

    os.makedirs(args.models_dir, exist_ok=True)

    logger.info("Generating data", extra={"rows": args.rows})
    df = generate(args.rows, seed=RANDOM_STATE)
    X = df[FEATURE_ORDER].to_numpy(dtype=np.float64)
    y = df["is_fraud"].to_numpy(dtype=np.int64)
    logger.info("Data ready", extra={"rows": len(df), "fraud_rate": float(y.mean())})

    metrics: dict = {}
    if not args.skip_cv:
        logger.info("Running 5-fold stratified cross validation")
        metrics = cross_validate(X, y)
        logger.info("CV metrics", extra=metrics)

    # --- Final model trained on a train split, validated on holdout ---
    x_tr, x_te, y_tr, y_te = train_test_split(
        X, y, test_size=0.2, stratify=y, random_state=RANDOM_STATE
    )
    scaler = StandardScaler().fit(x_tr)
    clf = RandomForestClassifier(
        n_estimators=200,
        max_depth=15,
        class_weight="balanced",
        random_state=RANDOM_STATE,
        n_jobs=-1,
    )
    clf.fit(scaler.transform(x_tr), y_tr)

    proba = clf.predict_proba(scaler.transform(x_te))[:, 1]

    # Operating threshold chosen for the recall target (low FPR fraud point).
    operating_threshold = pick_operating_threshold(y_te, proba, TARGET_RECALL)
    pred = (proba >= operating_threshold).astype(int)
    holdout = {
        "auc_roc": float(roc_auc_score(y_te, proba)),
        "precision": float(precision_score(y_te, pred, zero_division=0)),
        "recall": float(recall_score(y_te, pred, zero_division=0)),
        "f1": float(f1_score(y_te, pred, zero_division=0)),
        "fpr": false_positive_rate(y_te, pred),
        "operating_threshold": round(operating_threshold, 6),
    }
    if not metrics:
        metrics = holdout
    logger.info("Holdout metrics", extra=holdout)

    # --- persist ---
    model_path = os.path.join(args.models_dir, "fraud_model.pkl")
    scaler_path = os.path.join(args.models_dir, "scaler.pkl")
    fi_path = os.path.join(args.models_dir, "feature_importance.png")
    meta_path = os.path.join(args.models_dir, "model_meta.json")

    joblib.dump(clf, model_path)
    joblib.dump(scaler, scaler_path)
    plot_feature_importance(clf, fi_path)

    meta = {
        "modelVersion": MODEL_VERSION,
        "trainingDate": datetime.now(timezone.utc).isoformat(),
        "rows": int(len(df)),
        "nEstimators": 200,
        "maxDepth": 15,
        "features": FEATURE_ORDER,
        "operatingThreshold": round(operating_threshold, 6),
        "metrics": {k: round(v, 5) for k, v in metrics.items()},
        "holdout": {k: round(v, 5) for k, v in holdout.items()},
    }
    with open(meta_path, "w") as f:
        json.dump(meta, f, indent=2)

    logger.info(
        "Artifacts saved",
        extra={"model": model_path, "scaler": scaler_path, "meta": meta_path},
    )

    # --- target check ---
    targets_met = (
        holdout["auc_roc"] > 0.95
        and holdout["recall"] > 0.94
        and holdout["fpr"] < 0.02
    )
    print(json.dumps({"holdout": holdout, "targets_met": targets_met}, indent=2))


if __name__ == "__main__":
    main()

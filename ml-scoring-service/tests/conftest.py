"""Shared pytest fixtures: trains a tiny model so the API can be exercised."""
from __future__ import annotations

import os
import sys
from pathlib import Path

import joblib
import numpy as np
import pytest
from sklearn.ensemble import RandomForestClassifier
from sklearn.preprocessing import StandardScaler

# Ensure project root on path for `app` / `training` imports.
ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))

from app.config import FEATURE_ORDER  # noqa: E402
from training.generate_data import generate  # noqa: E402


@pytest.fixture(scope="session")
def tiny_model_dir(tmp_path_factory) -> Path:
    models_dir = tmp_path_factory.mktemp("models")
    df = generate(20_000, seed=42)
    X = df[FEATURE_ORDER].to_numpy(dtype=np.float64)
    y = df["is_fraud"].to_numpy(dtype=np.int64)

    scaler = StandardScaler().fit(X)
    clf = RandomForestClassifier(
        n_estimators=50, max_depth=10, class_weight="balanced", random_state=42, n_jobs=-1
    )
    clf.fit(scaler.transform(X), y)

    joblib.dump(clf, models_dir / "fraud_model.pkl")
    joblib.dump(scaler, models_dir / "scaler.pkl")
    return models_dir


@pytest.fixture()
def client(tiny_model_dir, monkeypatch):
    from fastapi.testclient import TestClient

    monkeypatch.setenv("ML_MODEL_PATH", str(tiny_model_dir / "fraud_model.pkl"))
    monkeypatch.setenv("ML_SCALER_PATH", str(tiny_model_dir / "scaler.pkl"))
    monkeypatch.setenv("ML_METADATA_PATH", str(tiny_model_dir / "model_meta.json"))

    # Clear cached settings so env overrides take effect.
    from app import config

    config.get_settings.cache_clear()

    from app.main import app

    with TestClient(app) as c:
        yield c

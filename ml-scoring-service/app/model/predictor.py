"""Model loading + inference wrapper."""
from __future__ import annotations

import json
import logging
import time
from pathlib import Path

import joblib
import numpy as np

from app.config import MODEL_VERSION, Settings
from app.features.preprocess import to_feature_array
from app.schemas.scoring import FeatureVector

logger = logging.getLogger(__name__)


class FraudPredictor:
    """Holds the trained RandomForest + scaler and serves predictions."""

    def __init__(self, settings: Settings) -> None:
        self._settings = settings
        self._model = None
        self._scaler = None
        self._metadata: dict = {}
        self._loaded = False

    def load(self) -> None:
        model_file = self._settings.model_file
        scaler_file = self._settings.scaler_file
        if not model_file.exists() or not scaler_file.exists():
            raise FileNotFoundError(
                f"Model artifacts missing. Expected {model_file} and {scaler_file}. "
                "Run `python training/train.py` first."
            )
        self._model = joblib.load(model_file)
        self._scaler = joblib.load(scaler_file)
        self._metadata = self._load_metadata(self._settings.metadata_file)
        self._loaded = True
        logger.info(
            "Model loaded",
            extra={"model_path": str(model_file), "version": self.model_version},
        )

    @staticmethod
    def _load_metadata(path: Path) -> dict:
        if path.exists():
            try:
                return json.loads(path.read_text())
            except Exception:  # noqa: BLE001
                logger.warning("Failed to parse model metadata", extra={"path": str(path)})
        return {}

    @property
    def loaded(self) -> bool:
        return self._loaded

    @property
    def model_version(self) -> str:
        return self._metadata.get("modelVersion", MODEL_VERSION)

    @property
    def metadata(self) -> dict:
        return self._metadata

    def _confidence(self, score: float) -> str:
        if score > self._settings.confidence_high:
            return "HIGH"
        if score >= self._settings.confidence_medium:
            return "MEDIUM"
        return "LOW"

    def predict(self, features: FeatureVector) -> tuple[float, bool, str, float]:
        """Return (fraudScore, isFraud, confidence, inferenceLatencyMs)."""
        if not self._loaded:
            raise RuntimeError("Model not loaded")

        start = time.perf_counter()
        x = to_feature_array(features)
        x_scaled = self._scaler.transform(x)
        proba = float(self._model.predict_proba(x_scaled)[0][1])
        latency_ms = (time.perf_counter() - start) * 1000.0

        is_fraud = proba >= self._settings.fraud_threshold
        confidence = self._confidence(proba)

        if latency_ms > self._settings.latency_warn_ms:
            logger.warning(
                "Inference latency exceeded SLA",
                extra={"latency_ms": round(latency_ms, 3), "sla_ms": self._settings.latency_warn_ms},
            )

        return round(proba, 6), bool(is_fraud), confidence, round(latency_ms, 3)

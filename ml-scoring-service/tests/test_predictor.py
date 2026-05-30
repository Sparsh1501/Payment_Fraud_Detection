"""Unit tests for feature preprocessing + predictor confidence logic."""
from __future__ import annotations

import numpy as np

from app.config import FEATURE_ORDER, get_settings
from app.features.preprocess import to_feature_array
from app.model.predictor import FraudPredictor
from app.schemas.scoring import FeatureVector


def _fv() -> FeatureVector:
    return FeatureVector(
        amount_log=6.2,
        hour_of_day=14,
        day_of_week=2,
        is_weekend=0,
        is_international=0,
        is_new_customer=0,
        account_age_days=800,
        velocity_1h=0,
        velocity_24h=1,
        amount_vs_avg=1.0,
        card_bin_risk_score=0.05,
        payment_method_encoded=1,
        ip_country_mismatch=0,
    )


def test_feature_array_order_and_shape():
    arr = to_feature_array(_fv())
    assert arr.shape == (1, len(FEATURE_ORDER))
    assert arr[0][1] == 14.0  # hour_of_day is second in FEATURE_ORDER
    assert np.isclose(arr[0][0], 6.2)


def test_confidence_thresholds():
    p = FraudPredictor(get_settings())
    assert p._confidence(0.9) == "HIGH"
    assert p._confidence(0.6) == "MEDIUM"
    assert p._confidence(0.5) == "MEDIUM"
    assert p._confidence(0.2) == "LOW"

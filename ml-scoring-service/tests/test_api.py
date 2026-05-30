"""Integration tests for the scoring API."""
from __future__ import annotations


def _low_risk_features() -> dict:
    return {
        "amount_log": 6.2,
        "hour_of_day": 14,
        "day_of_week": 2,
        "is_weekend": 0,
        "is_international": 0,
        "is_new_customer": 0,
        "account_age_days": 800,
        "velocity_1h": 0,
        "velocity_24h": 1,
        "amount_vs_avg": 1.0,
        "card_bin_risk_score": 0.05,
        "payment_method_encoded": 1,
        "ip_country_mismatch": 0,
    }


def _high_risk_features() -> dict:
    return {
        "amount_log": 13.0,
        "hour_of_day": 3,
        "day_of_week": 6,
        "is_weekend": 1,
        "is_international": 1,
        "is_new_customer": 1,
        "account_age_days": 1,
        "velocity_1h": 8,
        "velocity_24h": 20,
        "amount_vs_avg": 9.0,
        "card_bin_risk_score": 0.95,
        "payment_method_encoded": 0,
        "ip_country_mismatch": 1,
    }


def test_health(client):
    resp = client.get("/api/v1/health")
    assert resp.status_code == 200
    body = resp.json()
    assert body["modelLoaded"] is True
    assert body["status"] == "UP"


def test_model_info(client):
    resp = client.get("/api/v1/model/info")
    assert resp.status_code == 200
    body = resp.json()
    assert len(body["features"]) == 13


def test_score_low_risk(client):
    resp = client.post(
        "/api/v1/score",
        json={"transactionId": "tx-low", "features": _low_risk_features()},
    )
    assert resp.status_code == 200
    body = resp.json()
    assert 0.0 <= body["fraudScore"] <= 1.0
    assert body["transactionId"] == "tx-low"
    assert body["confidence"] in {"LOW", "MEDIUM", "HIGH"}


def test_score_high_risk_higher_than_low(client):
    low = client.post(
        "/api/v1/score", json={"transactionId": "l", "features": _low_risk_features()}
    ).json()
    high = client.post(
        "/api/v1/score", json={"transactionId": "h", "features": _high_risk_features()}
    ).json()
    assert high["fraudScore"] > low["fraudScore"]


def test_score_validation_error(client):
    bad = _low_risk_features()
    bad["hour_of_day"] = 99  # out of range
    resp = client.post("/api/v1/score", json={"transactionId": "bad", "features": bad})
    assert resp.status_code == 422

"""Pydantic request/response schemas for the scoring API."""
from __future__ import annotations

from pydantic import BaseModel, Field


class FeatureVector(BaseModel):
    """The 13 engineered features produced by the Java service."""

    amount_log: float = Field(..., description="log1p of transaction amount")
    hour_of_day: int = Field(..., ge=0, le=23)
    day_of_week: int = Field(..., ge=0, le=6)
    is_weekend: int = Field(..., ge=0, le=1)
    is_international: int = Field(..., ge=0, le=1)
    is_new_customer: int = Field(..., ge=0, le=1)
    account_age_days: int = Field(..., ge=0)
    velocity_1h: int = Field(..., ge=0)
    velocity_24h: int = Field(..., ge=0)
    amount_vs_avg: float = Field(..., ge=0)
    card_bin_risk_score: float = Field(..., ge=0, le=1)
    payment_method_encoded: int = Field(..., ge=0, le=3)
    ip_country_mismatch: int = Field(..., ge=0, le=1)


class ScoreRequest(BaseModel):
    transactionId: str
    features: FeatureVector


class ScoreResponse(BaseModel):
    transactionId: str
    fraudScore: float
    isFraud: bool
    confidence: str
    inferenceLatencyMs: float
    modelVersion: str


class HealthResponse(BaseModel):
    status: str
    modelLoaded: bool
    uptimeSeconds: float
    modelVersion: str


class ModelInfoResponse(BaseModel):
    modelVersion: str
    trainingDate: str | None
    features: list[str]
    fraudThreshold: float
    nEstimators: int | None
    maxDepth: int | None
    metrics: dict | None

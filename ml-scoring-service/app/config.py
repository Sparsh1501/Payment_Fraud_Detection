"""Application configuration loaded from environment variables."""
from __future__ import annotations

from functools import lru_cache
from pathlib import Path

from pydantic_settings import BaseSettings, SettingsConfigDict

# The 13-feature contract shared with the Java feature-engineering service.
# Order MATTERS: the model was trained on exactly this column order.
FEATURE_ORDER: list[str] = [
    "amount_log",
    "hour_of_day",
    "day_of_week",
    "is_weekend",
    "is_international",
    "is_new_customer",
    "account_age_days",
    "velocity_1h",
    "velocity_24h",
    "amount_vs_avg",
    "card_bin_risk_score",
    "payment_method_encoded",
    "ip_country_mismatch",
]

MODEL_VERSION = "1.0.0"


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_prefix="ML_",
        env_file=".env",
        extra="ignore",
        protected_namespaces=("settings_",),
    )

    app_name: str = "ml-scoring-service"
    model_path: str = "models/fraud_model.pkl"
    scaler_path: str = "models/scaler.pkl"
    metadata_path: str = "models/model_meta.json"

    # Decision thresholds for confidence labelling.
    confidence_high: float = 0.8
    confidence_medium: float = 0.5

    # Probability threshold above which a transaction is flagged isFraud=True.
    fraud_threshold: float = 0.5

    # Latency SLA: warn when inference exceeds this (ms).
    latency_warn_ms: float = 40.0

    @property
    def model_file(self) -> Path:
        return Path(self.model_path)

    @property
    def scaler_file(self) -> Path:
        return Path(self.scaler_path)

    @property
    def metadata_file(self) -> Path:
        return Path(self.metadata_path)


@lru_cache
def get_settings() -> Settings:
    return Settings()

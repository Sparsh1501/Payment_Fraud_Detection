"""FastAPI inference application for fraud scoring."""
from __future__ import annotations

import logging
import time
from contextlib import asynccontextmanager

from fastapi import Depends, FastAPI, HTTPException
from prometheus_client import Histogram
from prometheus_fastapi_instrumentator import Instrumentator

from app.config import FEATURE_ORDER, Settings, get_settings
from app.logging_config import configure_logging
from app.model.predictor import FraudPredictor
from app.schemas.scoring import (
    HealthResponse,
    ModelInfoResponse,
    ScoreRequest,
    ScoreResponse,
)

configure_logging()
logger = logging.getLogger(__name__)

INFERENCE_LATENCY = Histogram(
    "ml_inference_latency_ms",
    "Model inference latency in milliseconds",
    buckets=(1, 5, 10, 20, 30, 40, 50, 75, 100, 250),
)

_state: dict = {"predictor": None, "start_time": time.time()}


@asynccontextmanager
async def lifespan(app: FastAPI):
    settings = get_settings()
    predictor = FraudPredictor(settings)
    try:
        predictor.load()
    except FileNotFoundError as exc:
        # Allow the service to boot even without a model so /health is reachable.
        logger.error("Could not load model at startup", extra={"error": str(exc)})
    _state["predictor"] = predictor
    _state["start_time"] = time.time()
    yield
    _state["predictor"] = None


app = FastAPI(
    title="Fraud ML Scoring Service",
    description="Random Forest fraud scoring inference API",
    version="1.0.0",
    lifespan=lifespan,
)

Instrumentator().instrument(app).expose(app, endpoint="/metrics", include_in_schema=False)


def get_predictor() -> FraudPredictor:
    predictor: FraudPredictor | None = _state.get("predictor")
    if predictor is None or not predictor.loaded:
        raise HTTPException(status_code=503, detail="Model not loaded")
    return predictor


@app.post("/api/v1/score", response_model=ScoreResponse)
def score(
    request: ScoreRequest,
    predictor: FraudPredictor = Depends(get_predictor),
) -> ScoreResponse:
    fraud_score, is_fraud, confidence, latency_ms = predictor.predict(request.features)
    INFERENCE_LATENCY.observe(latency_ms)
    return ScoreResponse(
        transactionId=request.transactionId,
        fraudScore=fraud_score,
        isFraud=is_fraud,
        confidence=confidence,
        inferenceLatencyMs=latency_ms,
        modelVersion=predictor.model_version,
    )


@app.get("/api/v1/health", response_model=HealthResponse)
def health() -> HealthResponse:
    predictor: FraudPredictor | None = _state.get("predictor")
    loaded = bool(predictor and predictor.loaded)
    return HealthResponse(
        status="UP" if loaded else "DEGRADED",
        modelLoaded=loaded,
        uptimeSeconds=round(time.time() - _state["start_time"], 2),
        modelVersion=predictor.model_version if loaded else "unknown",
    )


@app.get("/api/v1/model/info", response_model=ModelInfoResponse)
def model_info(
    settings: Settings = Depends(get_settings),
    predictor: FraudPredictor = Depends(get_predictor),
) -> ModelInfoResponse:
    meta = predictor.metadata
    return ModelInfoResponse(
        modelVersion=predictor.model_version,
        trainingDate=meta.get("trainingDate"),
        features=FEATURE_ORDER,
        fraudThreshold=settings.fraud_threshold,
        nEstimators=meta.get("nEstimators"),
        maxDepth=meta.get("maxDepth"),
        metrics=meta.get("metrics"),
    )

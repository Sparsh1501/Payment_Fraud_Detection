# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [1.0.0] - 2026-05-30

### Added

- Initial release of the Real-Time Payment Fraud Detection Pipeline.
- **Java fraud-detection-service** (Spring Boot 3.3, Java 17):
  - Kafka consumer/producer for `payment.events`, `fraud.decisions`,
    `fraud.alerts`, `payment.events.dlq`.
  - Layered decision engine: hard rules → ML thresholds → velocity update.
  - Feature engineering (13 numeric features) backed by Redis velocity
    counters and a static BIN risk table.
  - Resilience4j circuit breaker around the ML call with REVIEW fallback.
  - JPA / Flyway schema (`transactions`, `fraud_cases`, `model_versions`).
  - Dashboard REST API: analytics summary, time series, top merchants,
    model performance, transactions list, synchronous simulator.
  - Fraud case management endpoints for analyst triage.
  - Micrometer metrics + Prometheus scraping endpoint.
  - JUnit 5 unit tests + Testcontainers integration test.
- **Python ml-scoring-service** (FastAPI, scikit-learn):
  - Synthetic dataset generator with realistic fraud patterns
    (`random_state=42`, ~2% fraud rate).
  - RandomForest training pipeline with 5-fold stratified CV and
    operating-threshold tuning. Offline targets met:
    AUC > 0.95, recall > 0.94, FPR < 0.02.
  - FastAPI inference app with `/api/v1/score`, `/api/v1/health`,
    `/api/v1/model/info` and a Prometheus `/metrics` endpoint.
  - Sub-30 ms inference; warning logged if > 40 ms.
  - Pytest suite covering preprocessing and the API surface.
- **Infrastructure**:
  - `docker-compose.yml` orchestrating eight services
    (Zookeeper, Kafka, Postgres, Redis, ML service, Java service,
    Prometheus, Grafana).
  - Provisioned Grafana dashboard with end-to-end pipeline metrics.

[Unreleased]: https://github.com/Sparsh1501/Payment_Fraud_Detection/compare/v1.0.0...HEAD
[1.0.0]: https://github.com/Sparsh1501/Payment_Fraud_Detection/releases/tag/v1.0.0

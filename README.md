# Real-Time Payment Fraud Detection Pipeline

[![CI](https://github.com/Sparsh1501/Payment_Fraud_Detection/actions/workflows/ci.yml/badge.svg)](https://github.com/Sparsh1501/Payment_Fraud_Detection/actions/workflows/ci.yml)
[![CodeQL](https://github.com/Sparsh1501/Payment_Fraud_Detection/actions/workflows/codeql.yml/badge.svg)](https://github.com/Sparsh1501/Payment_Fraud_Detection/actions/workflows/codeql.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Java 17](https://img.shields.io/badge/Java-17-007396?logo=openjdk&logoColor=white)](https://adoptium.net/)
[![Spring Boot 3.3](https://img.shields.io/badge/Spring%20Boot-3.3-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Python 3.11](https://img.shields.io/badge/Python-3.11-3776AB?logo=python&logoColor=white)](https://www.python.org/)
[![FastAPI](https://img.shields.io/badge/FastAPI-0.115-009688?logo=fastapi&logoColor=white)](https://fastapi.tiangolo.com/)
[![Kafka](https://img.shields.io/badge/Apache%20Kafka-3.x-231F20?logo=apachekafka&logoColor=white)](https://kafka.apache.org/)
[![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)](https://docs.docker.com/compose/)

A production-style fraud detection pipeline that ingests payment events, scores
them with a trained Random Forest, and emits sub-50 ms ALLOW / BLOCK / REVIEW
decisions before transaction authorisation.

## Architecture

```
                  ┌─────────────────────────┐
   Payment Event ─►   Kafka payment.events  │
                  └────────────┬────────────┘
                               │
                  ┌────────────▼────────────────────────────┐
                  │ Fraud Detection Service (Java / Boot 3) │
                  │  ┌─────────────┐  ┌──────────────────┐  │
                  │  │ Feature Eng │  │  Decision Engine │  │
                  │  │  (13 feats) │──►   L1 hard rules  │  │
                  │  │ Redis cache │  │   L2 ML thresh.  │  │
                  │  └──────┬──────┘  │   L3 vel update  │  │
                  │         │         └──────┬───────────┘  │
                  └─────────┼────────────────┼──────────────┘
                            │                │
              ┌─────────────▼───┐            │
              │ ML Scoring API   │            │
              │ (Python/FastAPI) │            │
              │  RandomForest    │            │
              └──────────────────┘            │
                                              │
                ┌─────────────────────────────▼──────────────────┐
                │  Kafka  fraud.decisions   │  fraud.alerts      │
                └─────────┬───────────────────────────┬──────────┘
                          │                           │
                ┌─────────▼─────────┐       ┌─────────▼─────────┐
                │ Decision Audit    │       │  Alert Consumer   │
                │ Postgres tx store │       │  Cases / Logs     │
                └───────────────────┘       └───────────────────┘
                          │
                ┌─────────▼─────────┐
                │  Dashboard REST   │  /api/v1/analytics, /transactions, /fraud/cases
                │  + /api/v1/simulate (synchronous E2E)
                └───────────────────┘

           Prometheus  ◄── /actuator/prometheus, /metrics
                ▲
                └── Grafana dashboard (fraud rate, latencies, decisions, lag)
```

## Tech stack

- **Java 17** + **Spring Boot 3.3** (Gradle) — orchestrator, REST, Kafka I/O
- **Python 3.11** + **FastAPI** + **scikit-learn** — model training & inference
- **Apache Kafka 3.x** + **Zookeeper** — event streaming
- **PostgreSQL 15** — transaction + case storage (Flyway migrations)
- **Redis 7** — feature store, velocity counters, idempotency
- **Resilience4j** — circuit breaker on the ML call
- **Micrometer + Prometheus + Grafana** — metrics & dashboards
- **JUnit 5 + Testcontainers** (Postgres / Redis / Kafka) and **Pytest**
- **Swagger / OpenAPI 3** on both services

## Repository layout

```
fraud-detection-pipeline/
├── fraud-detection-service/       Java Spring Boot (port 8080)
├── ml-scoring-service/            Python FastAPI (port 8001)
├── observability/
│   ├── prometheus/prometheus.yml
│   └── grafana/                   Provisioned datasource + dashboard
├── docker-compose.yml             8 containers
├── .env.example
└── README.md
```

## Quick start

### 1) Run everything with Docker

```bash
cp .env.example .env
docker compose up --build
```

The ML service trains a model on first boot if no artifacts exist (use
`ML_TRAIN_ROWS` to size the dataset; default 300k rows). Subsequent starts
reuse `models/fraud_model.pkl`.

Endpoints once stack is healthy:

| Service | URL |
| --- | --- |
| Fraud detection (Swagger) | http://localhost:8080/swagger-ui.html |
| ML scoring (Swagger) | http://localhost:8001/docs |
| Prometheus | http://localhost:9090 |
| Grafana (admin/admin) | http://localhost:3000 |

### 2) Run an end-to-end simulation

```bash
curl -s -X POST http://localhost:8080/api/v1/simulate \
  -H 'Content-Type: application/json' \
  -d '{
    "merchantId": "merchant-A",
    "amount": 750000.00,
    "currency": "INR",
    "paymentMethod": "CARD",
    "cardBin": "411111",
    "cardLast4": "1234",
    "cardCountry": "US",
    "ipAddress": "8.8.8.8",
    "deviceId": "device-A",
    "billingCountry": "IN",
    "shippingCountry": "IN",
    "customerEmail": "buyer@example.com",
    "isNewCustomer": true,
    "accountAgeDays": 1
  }' | jq
```

Expected: a `BLOCK` decision (Layer 1 hard rule for new-customer + high amount).

### 3) Run the dashboard endpoints

```bash
curl -s http://localhost:8080/api/v1/analytics/summary       | jq
curl -s http://localhost:8080/api/v1/analytics/timeseries?days=7   | jq
curl -s http://localhost:8080/api/v1/analytics/top-merchants?limit=10 | jq
curl -s http://localhost:8080/api/v1/analytics/model-performance     | jq
curl -s http://localhost:8080/api/v1/transactions?page=0&size=20     | jq
```

## Local development

### Java service

```bash
cd fraud-detection-service
./gradlew clean build           # compile + run unit tests
./gradlew test --tests '*IT'    # run the Testcontainers integration test (needs Docker)
./gradlew bootRun
```

### Python ML service

```bash
cd ml-scoring-service
python -m venv .venv && source .venv/bin/activate    # Linux/macOS
pip install -r requirements.txt
PYTHONPATH=. python training/train.py --rows 2000000 # full target run
PYTHONPATH=. pytest -q                               # unit + API tests
PYTHONPATH=. uvicorn app.main:app --port 8001
```

Training prints:
```json
{ "holdout": { "auc_roc": 0.99..., "recall": 0.94+, "fpr": <0.02 }, "targets_met": true }
```
and writes `models/fraud_model.pkl`, `models/scaler.pkl`,
`models/feature_importance.png`, and `models/model_meta.json`.

## Pipeline contracts

### Payment event (`payment.events`)

```json
{
  "eventId": "uuid",
  "transactionId": "uuid",
  "merchantId": "string",
  "amount": 1500.00,
  "currency": "INR",
  "paymentMethod": "CARD|UPI|NETBANKING|WALLET",
  "cardBin": "411111",
  "cardLast4": "1234",
  "cardCountry": "IN",
  "ipAddress": "103.x.x.x",
  "deviceId": "string",
  "userAgent": "string",
  "billingCountry": "IN",
  "shippingCountry": "IN",
  "customerEmail": "string",
  "customerPhone": "string",
  "isNewCustomer": true,
  "accountAgeDays": 5,
  "timestamp": "ISO-8601"
}
```

### Decision (`fraud.decisions` / `fraud.alerts`)

```json
{
  "transactionId": "uuid",
  "decision": "ALLOW|BLOCK|REVIEW",
  "fraudScore": 0.87,
  "decisionLayer": "ML|RULE|COMBINED",
  "blockedReason": "string or null",
  "processingLatencyMs": 45,
  "timestamp": "ISO-8601"
}
```

## Decision logic

1. **Hard rules** (no ML call):
   - new customer (account age < 7d) AND amount > 500,000 INR → BLOCK
   - device velocity in last 1h > 10 → BLOCK
   - cardBIN in static blocklist → BLOCK
2. **ML score** (Random Forest):
   - score ≥ 0.7 → BLOCK
   - 0.4 ≤ score < 0.7 → REVIEW (case persisted, transaction allowed)
   - score < 0.4 → ALLOW
3. **Post-decision**: velocity counters in Redis are always updated.

If the ML service fails or times out (40 ms), the circuit breaker fires and
the decision falls back to **REVIEW** — never dropped.

## Latency budget (each stage timed via Micrometer)

| Stage | Budget |
| --- | --- |
| Kafka consume → feature engineering | < 5 ms |
| Feature engineering → ML call | < 5 ms |
| ML inference (Python) | < 30 ms |
| ML response → decision | < 5 ms |
| Decision → Kafka produce | < 5 ms |
| **End-to-end** | **< 50 ms** |

Breaches are logged as warnings.

## Metrics

Exposed at `/actuator/prometheus`:

- `fraud.decisions.total` (tags: decision, decisionLayer, merchantId)
- `fraud.pipeline.latency` (timer with histograms + p50/p95/p99)
- `fraud.ml.latency` (timer with histograms + p50/p95/p99)
- `fraud.score.distribution` (counter by bucket: 0-0.3 / 0.3-0.5 / 0.5-0.7 / 0.7-1.0)
- `fraud.velocity.hits` (counter, tagged by rule)
- `fraud.stage.latency` (per-stage timer)
- Kafka consumer lag via the Spring Kafka Micrometer binder

The ML service additionally exposes `ml_inference_latency_ms_*` and the
default `prometheus_fastapi_instrumentator` HTTP series.

## Database schema (Flyway, V1/V2)

- `transactions` — every scored event with decision metadata.
- `fraud_cases` — `REVIEW` decisions queued for analyst triage; analysts
  call `PATCH /api/v1/fraud/cases/{id}` with `CONFIRMED_FRAUD` or
  `FALSE_POSITIVE` to close.
- `model_versions` — registry of trained models with offline AUC / precision /
  recall / FPR.

## Testing

- **Java unit tests**: `./gradlew test`
  - `FeatureEngineeringServiceTest` asserts all 13 features for a known event.
  - `DecisionEngineTest` covers hard-rule blocks, ML thresholds, and ML
    fallback to REVIEW.
  - `IpGeoServiceTest`, `BinRiskServiceTest`.
- **Java Testcontainers IT**: `SimulatePipelineIT` boots Postgres + Redis +
  Kafka, mocks the ML client, and exercises `POST /api/v1/simulate`.
- **Python tests**: `PYTHONPATH=. pytest -q` from `ml-scoring-service/`.
  Trains a tiny model in a temp dir and exercises `/score`, `/health`,
  `/model/info` plus the preprocessing layer.

## Configuration knobs

`application.yml` (`fraud-detection-service`) and `.env` cover thresholds,
timeouts, velocity windows, hard-block limits, and the circuit-breaker config.
The most operationally relevant ones:

```yaml
ml-service:
  base-url: http://ml-scoring-service:8001
  timeout-ms: 40
  circuit-breaker-threshold: 5

fraud:
  score-threshold-block: 0.7
  score-threshold-review: 0.4
  velocity-window-1h: 3600
  velocity-window-24h: 86400
  fallback-on-ml-failure: REVIEW
  hard-block:
    new-customer-amount-limit: 500000
    new-customer-max-account-age-days: 7
    device-velocity-1h-limit: 10
    bin-blocklist: "999999,666666,000000"
```

## Contributing

Contributions are very welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md)
for the development setup, branching model, commit conventions, and PR
checklist. By participating in this project you agree to abide by our
[Code of Conduct](CODE_OF_CONDUCT.md).

Quick paths in:

- [Open issues](../../issues) — bugs and feature requests are triaged here.
- [Discussions](../../discussions) — usage questions and design proposals.
- Found a security issue? Please follow [SECURITY.md](SECURITY.md) and **do
  not** open a public issue.

## Roadmap

A non-exhaustive list of things on the roadmap (PRs welcome):

- Real GeoIP resolver (MaxMind) replacing the deterministic stub.
- gRPC transport between the Java service and the Python ML service.
- Online learning / streaming feature updates from `fraud.decisions`.
- Multi-model A/B routing keyed by `model_versions.is_active`.
- Replay tooling for `payment.events.dlq`.

## Releases

Versioning follows [SemVer](https://semver.org/). Notable changes are tracked
in [CHANGELOG.md](CHANGELOG.md). On each `vX.Y.Z` tag, CI builds and pushes
both Docker images to GHCR (see `.github/workflows/release.yml`).

## License

Distributed under the MIT License. See [LICENSE](LICENSE) for details.

## Acknowledgements

Inspired by how real fraud platforms (PayU, Razorpay, Stripe Radar) layer hard
rules, statistical features, and ML models behind tight latency budgets.
Built with Spring Boot, FastAPI, scikit-learn, Kafka, Postgres, Redis,
Prometheus, and Grafana.

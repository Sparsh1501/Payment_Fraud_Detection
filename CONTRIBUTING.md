# Contributing

Thanks for your interest in improving the Real-Time Payment Fraud Detection
Pipeline! This document explains how to set up the project, run the test
suite, and submit changes.

## Code of conduct

By participating you agree to abide by our [Code of Conduct](CODE_OF_CONDUCT.md).

## Reporting bugs and proposing features

Please use the GitHub issue tracker:

- **Bug reports** — please include the service involved (Java orchestrator,
  Python ML service, Kafka topic, etc.), reproduction steps, expected vs
  actual behaviour, and relevant logs.
- **Feature requests** — describe the use case first, then the proposed
  solution. We try to be conservative about adding new top-level features.
- **Security issues** — see [SECURITY.md](SECURITY.md). Please do **not** open
  a public issue.

## Local development

### Prerequisites

| Tool | Version |
| --- | --- |
| JDK | 17 |
| Python | 3.11+ |
| Docker | 24+ (for Testcontainers and `docker compose`) |
| Git | 2.30+ |

### Java service

```bash
cd fraud-detection-service
./gradlew clean build               # compile + run unit tests
./gradlew integrationTest           # Testcontainers tests (requires Docker)
./gradlew bootRun                   # run locally on :8080
```

### Python ML service

```bash
cd ml-scoring-service
python -m venv .venv
source .venv/bin/activate           # Linux/macOS
# .venv\Scripts\Activate.ps1        # Windows PowerShell
pip install -r requirements.txt

PYTHONPATH=. python training/train.py --rows 200000 --skip-cv
PYTHONPATH=. pytest -q
PYTHONPATH=. uvicorn app.main:app --port 8001
```

### Full stack

```bash
cp .env.example .env
docker compose up --build
```

## Branching and commits

- **Branches** — work on a feature branch off `main`. Suggested naming:
  `feat/<short-name>`, `fix/<short-name>`, `chore/<short-name>`,
  `docs/<short-name>`.
- **Commits** — we encourage [Conventional Commits](https://www.conventionalcommits.org/):
  ```
  feat(decision): add device-velocity hard rule
  fix(ml-service): correct confidence threshold edge case
  docs(readme): clarify Grafana setup
  ```
- Keep commits focused. Squash trivial fixups before opening a PR.

## Pull request checklist

Before opening a PR, please make sure:

- [ ] `./gradlew build` passes (unit tests).
- [ ] `pytest` passes in `ml-scoring-service/`.
- [ ] If you changed model code, you've re-run `training/train.py` and
      confirmed the offline targets are still met.
- [ ] You've updated relevant documentation (README, code comments, OpenAPI).
- [ ] You've added tests for new behaviour. Bug fixes should include a
      regression test.

CI runs the same checks; PRs that fail CI cannot be merged.

## Style

- **Java** — follow the existing Spring Boot idioms in this repo. Use Lombok
  sparingly. Records for DTOs/events. `@Transactional` for DB writes that span
  multiple statements. Keep methods short.
- **Python** — PEP 8, type hints on public functions, prefer dataclasses /
  Pydantic models over loose dicts. Black-compatible formatting (line length
  100).
- **YAML/JSON** — 2-space indentation. The `.editorconfig` enforces this.

## Adding a new feature to the model

When you add a feature to the ML model, you need to keep three places in sync:

1. The Python contract in `ml-scoring-service/app/config.py`
   (`FEATURE_ORDER`).
2. The matching Pydantic schema in
   `ml-scoring-service/app/schemas/scoring.py`.
3. The Java DTO `com.fraud.dto.FeatureVector` and the
   `FeatureEngineeringService` that builds it.

Then re-train the model, update `models/model_meta.json` (auto-generated),
and add an assertion in `FeatureEngineeringServiceTest`.

## Releasing

Releases are tagged from `main`. CI builds Docker images for both services on
release tags (see `.github/workflows/`).

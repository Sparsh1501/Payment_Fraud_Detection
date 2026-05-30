#!/usr/bin/env bash
set -euo pipefail

MODEL_PATH="${ML_MODEL_PATH:-models/fraud_model.pkl}"
SCALER_PATH="${ML_SCALER_PATH:-models/scaler.pkl}"
TRAIN_ROWS="${ML_TRAIN_ROWS:-300000}"

if [[ ! -f "$MODEL_PATH" || ! -f "$SCALER_PATH" ]]; then
  echo "[entrypoint] No model artifacts found. Training a model (rows=$TRAIN_ROWS)..."
  python training/train.py --rows "$TRAIN_ROWS" --skip-cv
else
  echo "[entrypoint] Existing model artifacts found at $MODEL_PATH"
fi

exec uvicorn app.main:app --host 0.0.0.0 --port 8001 --workers "${ML_SERVICE_WORKERS:-4}"

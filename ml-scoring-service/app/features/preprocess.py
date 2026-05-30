"""Feature validation + ordering into the model's expected matrix."""
from __future__ import annotations

import numpy as np

from app.config import FEATURE_ORDER
from app.schemas.scoring import FeatureVector


def to_feature_array(features: FeatureVector) -> np.ndarray:
    """Convert a validated FeatureVector into a 2D array in training order."""
    values = features.model_dump()
    row = [float(values[name]) for name in FEATURE_ORDER]
    return np.asarray([row], dtype=np.float64)

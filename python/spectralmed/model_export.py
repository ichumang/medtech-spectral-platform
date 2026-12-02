"""Export of trained scikit-learn classifiers to the platform's model file
format ("spm-model/1", read by io.github.ichumang.spectral.ai.ModelLoader),
and the model registry with SHA-256 per file."""

from __future__ import annotations

import hashlib
import json
from pathlib import Path

import numpy as np


def logistic(scaler, clf, name: str, version: str, features: list[str], threshold: float, meta: dict) -> dict:
    """StandardScaler + LogisticRegression (binary)."""
    return {"schema": "spm-model/1", "name": name, "version": version, "type": "logistic",
            "features": list(features), "threshold": float(threshold),
            "standardize": {"mean": [float(v) for v in scaler.mean_], "scale": [float(v) for v in scaler.scale_]},
            "coef": [float(v) for v in clf.coef_[0]], "intercept": float(clf.intercept_[0]), "meta": meta}


def gbt(gb, name: str, version: str, features: list[str], threshold: float, meta: dict) -> dict:
    """GradientBoostingClassifier with log-loss, binary."""
    p = float(gb.init_.class_prior_[1])
    trees = []
    for est in gb.estimators_[:, 0]:
        t = est.tree_
        trees.append({"feature": [int(v) for v in t.feature], "threshold": [float(v) for v in t.threshold],
                      "left": [int(v) for v in t.children_left], "right": [int(v) for v in t.children_right],
                      "value": [float(v) for v in t.value[:, 0, 0]]})
    return {"schema": "spm-model/1", "name": name, "version": version, "type": "gbt",
            "features": list(features), "threshold": float(threshold),
            "init_logodds": float(np.log(p / (1.0 - p))), "learning_rate": float(gb.learning_rate),
            "trees": trees, "meta": meta}


def write(model: dict, path: Path) -> str:
    """Writes the model file; returns its SHA-256 (hex)."""
    data = json.dumps(model, separators=(",", ":")).encode()
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(data)
    return hashlib.sha256(data).hexdigest()


def register(registry: Path, name: str, version: str, file: str, sha256: str) -> None:
    reg = json.loads(registry.read_text()) if registry.exists() else {"models": []}
    reg["models"] = [m for m in reg["models"] if m["name"] != name]
    reg["models"].append({"name": name, "version": version, "file": file, "sha256": sha256})
    reg["models"].sort(key=lambda m: m["name"])
    registry.write_text(json.dumps(reg, indent=1) + "\n")

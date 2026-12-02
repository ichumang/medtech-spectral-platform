"""Models trained in Python give the same probabilities when the Java
runtime evaluates the exported file (no train/serve skew)."""

import json
import subprocess
from pathlib import Path

import numpy as np
import pytest
from sklearn.ensemble import GradientBoostingClassifier
from sklearn.linear_model import LogisticRegression
from sklearn.preprocessing import StandardScaler

from spectralmed import model_export

ROOT = Path(__file__).resolve().parents[2]


def java_eval(model_path: Path, sha: str, x: np.ndarray, tmp: Path) -> np.ndarray:
    inp, out = tmp / "in.json", tmp / "out.json"
    inp.write_text(json.dumps({"x": x.tolist()}))
    subprocess.run(["java", "-cp", str(ROOT / "build/classes/main"), "io.github.ichumang.spectral.cli.ModelEval",
                    str(model_path), sha, str(inp), str(out)], check=True, capture_output=True)
    return np.asarray(json.loads(out.read_text())["p"])


def data(seed=3):
    rng = np.random.default_rng(seed)
    x = rng.normal(size=(400, 5)) * [1, 10, 0.1, 3, 1] + [0, 50, 1, -2, 0]
    score = x[:, 0] + 0.1 * x[:, 1] - 20 * x[:, 2] + rng.normal(size=400)
    y = (score > np.median(score)).astype(int)
    return x, y


@pytest.mark.req("AI-04")
def test_logistic_export_is_equivalent(tmp_path):
    x, y = data()
    sc = StandardScaler().fit(x)
    lr = LogisticRegression(max_iter=1000).fit(sc.transform(x), y)
    m = model_export.logistic(sc, lr, "toy-lr", "0.0.1", [f"f{i}" for i in range(5)], 0.5, {})
    sha = model_export.write(m, tmp_path / "lr.json")
    p = java_eval(tmp_path / "lr.json", sha, x, tmp_path)
    assert np.max(np.abs(p - lr.predict_proba(sc.transform(x))[:, 1])) < 1e-12


@pytest.mark.req("AI-04")
def test_gbt_export_is_equivalent(tmp_path):
    x, y = data(4)
    gb = GradientBoostingClassifier(n_estimators=60, max_depth=3, learning_rate=0.1, random_state=0).fit(x, y)
    m = model_export.gbt(gb, "toy-gbt", "0.0.1", [f"f{i}" for i in range(5)], 0.5, {})
    sha = model_export.write(m, tmp_path / "gbt.json")
    p = java_eval(tmp_path / "gbt.json", sha, x, tmp_path)
    assert np.max(np.abs(p - gb.predict_proba(x)[:, 1])) < 1e-12


@pytest.mark.req("AI-01")
def test_java_refuses_a_model_with_the_wrong_hash(tmp_path):
    x, y = data()
    sc = StandardScaler().fit(x)
    lr = LogisticRegression(max_iter=1000).fit(sc.transform(x), y)
    m = model_export.logistic(sc, lr, "toy-lr", "0.0.1", [f"f{i}" for i in range(5)], 0.5, {})
    model_export.write(m, tmp_path / "lr.json")
    with pytest.raises(subprocess.CalledProcessError) as e:
        java_eval(tmp_path / "lr.json", "0" * 64, x, tmp_path)
    assert b"SecurityException" in e.value.stderr

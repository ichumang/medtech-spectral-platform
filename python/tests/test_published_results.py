"""The published results (docs/results/*.json, shown in docs/results/*.md)
follow from the published outputs in data/*.csv under the evaluation
protocols in spectralmed/evaluation.py. Runs in the public repository too,
where the algorithms that produced data/*.csv are not included."""

from __future__ import annotations

import json
import math 

import pandas as pd
import pytest

from conftest import ROOT
from spectralmed import evaluation


def same(a, b) -> bool:
    if isinstance(a, dict):
        return isinstance(b, dict) and a.keys() == b.keys() and all(same(a[k], b[k]) for k in a)
    if isinstance(a, (list, tuple)):
        return isinstance(b, (list, tuple)) and len(a) == len(b) and all(same(x, y) for x, y in zip(a, b))
    if isinstance(a, float) or isinstance(b, float):
        return (math.isnan(a) and math.isnan(b)) or math.isclose(a, b, rel_tol=1e-12, abs_tol=1e-12)
    return a == b


def published(name: str):
    return json.loads((ROOT / f"docs/results/{name}.json").read_text())


@pytest.mark.req("VER-01")
def test_bruit_results_follow_from_published_decisions():
    r = evaluation.bruit_summary(pd.read_csv(ROOT / "data/bruit_eval.csv"), pd.read_csv(ROOT / "data/bruit_patients.csv"))
    assert same(r, published("bruit"))


@pytest.mark.req("VER-01")
def test_radar_results_follow_from_published_seconds():
    r = evaluation.radar_summary(pd.read_csv(ROOT / "data/radar_eval.csv"), pd.read_csv(ROOT / "data/radar_events.csv"))
    assert same(r, published("radar"))


@pytest.mark.req("VER-01")
def test_respiration_results_follow_from_published_windows():
    if not (ROOT / "data/resp_eval.csv").exists():
        pytest.skip("App A not evaluated yet: needs the BIDMC recordings (docs/data.md)")
    r = evaluation.resp_summary(pd.read_csv(ROOT / "data/resp_eval.csv", dtype={"subject": str}))
    assert same(r, published("respiration"))

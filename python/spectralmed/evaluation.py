"""Evaluation protocols of the three applications: how the published
numbers in docs/results/*.json are computed from the per-window,
per-second and per-recording outputs in data/*.csv. Used by the result
pipelines and by the test that recomputes the published results."""

from __future__ import annotations

import numpy as np
import pandas as pd

from spectralmed import metrics

# ---- App C: fistula bruit screening -------------------------------------------------------------


def bruit_summary(d: pd.DataFrame, patients: pd.DataFrame) -> dict:
    """Test split. Recording level on recordings that passed the quality gate; patient level on
    patients with a decision (REFER or NO_REFERRAL), labelled by their worst site."""
    te = d[d.split == "test"]
    gate = {"artefact_caught": int(((te.artefact == 1) & (te.quality_ok == 0)).sum()),
            "artefact_total": int((te.artefact == 1).sum()),
            "clean_rejected": int(((te.artefact == 0) & (te.quality_ok == 0)).sum()),
            "clean_total": int((te.artefact == 0).sum())}
    ok = te[te.quality_ok == 1]
    rec = metrics.binary(ok.label_site, ok.decision == "REFER")
    rec["auc"] = metrics.roc_auc(ok.label_site, ok.p)
    pat = te.groupby("patient").agg(label=("label", "first")).join(patients.set_index("patient"))
    pat["status"] = pat.decision.str.replace("REPEAT_RECORDING", "REPEAT")
    done = pat[pat.status != "REPEAT"]
    pm = metrics.binary(done.label, done.status == "REFER")
    return {"gate": gate, "recording": rec, "patient": pm, "n_test_patients": int(te.patient.nunique()),
            "n_test_recordings": int(len(te)), "patients_repeat": int((pat.status == "REPEAT").sum()),
            "high_flow_test_patients": int(te.groupby("patient").high_flow.first().sum())}


# ---- App B: neonatal radar apnea monitor --------------------------------------------------------

DETECT_WINDOW_S = (10, 25)   # an apnea counts as detected if its alarm starts 10-25 s after onset


def radar_score_alarms(alarm_starts, events: pd.DataFrame, ids, hours: float) -> dict:
    """alarm_starts: (recording id, second) of each alarm onset."""
    ap = events[(events.kind == "apnea") & events.id.isin(ids)]
    lo, hi = DETECT_WINDOW_S
    matched, lat = set(), []
    false = late = 0
    for rid, s in alarm_starts:
        hit = ap[(ap.id == rid) & (s >= ap.start_s + lo) & (s <= ap.start_s + hi)]
        inside = ap[(ap.id == rid) & (s > ap.start_s + hi) & (s <= ap.end_s + 5)]
        if len(hit):
            key = (rid, float(hit.start_s.iloc[0]))
            if key not in matched:
                matched.add(key)
                lat.append(s - hit.start_s.iloc[0])
        elif len(inside):
            late += 1                      # alarm during the apnea but after 25 s: counted as missed, not false
        else:
            false += 1
    n = len(ap)
    return {"events": n, "detected": len(matched), "sensitivity": len(matched) / n if n else float("nan"),
            "sensitivity_ci": metrics.wilson(len(matched), n), "late_alarms": late, "false_alarms": false,
            "false_per_hour": false / hours, "latency_median_s": float(np.median(lat)) if lat else float("nan"),
            "latency_max_s": float(np.max(lat)) if lat else float("nan")}


def radar_summary(d: pd.DataFrame, events: pd.DataFrame) -> dict:
    te = d[d.split == "test"]
    al = []
    for rid, g in te.groupby("id", sort=False):
        on = g.apnea_alarm.to_numpy()
        starts = np.flatnonzero(np.diff(np.concatenate([[0], on])) == 1)
        al += [(rid, int(g.second.iloc[i])) for i in starts]
    hours = len(te) / 3600
    sc = radar_score_alarms(al, events, te.id.unique(), hours)
    pauses = events[(events.kind == "pause") & events.id.isin(te.id.unique())]
    pause_alarms = sum(1 for rid, s in al if len(pauses[(pauses.id == rid) & (s >= pauses.start_s) & (s <= pauses.end_s + 10)]))
    br = te[(te.absent == 0) & (te.motion == 0) & (te.state == "BREATHING")]
    rr = metrics.bland_altman(br.rr_bpm, br.rr_est)
    rr["within5"] = float((np.abs(br.rr_est - br.rr_bpm) <= 5).mean())
    hr = metrics.bland_altman(br.hr_bpm, br.hr_est)
    hr["within10"] = float((np.abs(br.hr_est - br.hr_bpm) <= 10).mean())
    return {"apnea": sc, "pause_alarms": pause_alarms, "pauses": int(len(pauses)), "rr": rr, "hr": hr,
            "test_recordings": int(te.id.nunique()), "hours": hours,
            "motion_seconds_flagged": float(te[te.motion == 1].motion_est.mean())}


# ---- App A: ward respiratory monitor ------------------------------------------------------------

GOOD_BPM = 3.0               # a rate within 3 breaths/min of the reference counts as correct
ARMS_LIMIT = 3.0             # primary acceptance criterion
ANNOTATOR_LIMIT = 2.0        # windows whose two annotators differ by more are excluded
MIN_COVERAGE_KEPT = 0.7      # the gate must keep >= 70 % of the fusion rule's coverage


def resp_split(subject) -> str:
    return "test" if int(subject) % 10 in (3, 7, 9) else "train"


def resp_usable(d: pd.DataFrame) -> pd.DataFrame:
    """Windows with a reference the two annotators agree on."""
    both = d.rr_ref_ann1.notna() & d.rr_ref_ann2.notna()
    agree = ~both | ((d.rr_ref_ann1 - d.rr_ref_ann2).abs() <= ANNOTATOR_LIMIT)
    return d[d.rr_ref.notna() & agree]


def arms(ref, est) -> float:
    e = np.asarray(est, float) - np.asarray(ref, float)
    return float(np.sqrt(np.mean(e ** 2))) if len(e) else float("nan")


def resp_summary(d: pd.DataFrame) -> dict:
    te = resp_usable(d[d.split == "test"])
    out = {"test_subjects": int(te.subject.nunique()), "windows": int(len(te))}
    for name, col in (("rule", "rr_fused"), ("gate", "rr_shown")):
        s = te[te[col].notna()]
        ba = metrics.bland_altman(s.rr_ref, s[col]) if len(s) > 1 else {}
        within = int(((s[col] - s.rr_ref).abs() <= GOOD_BPM).sum())
        out[name] = {"shown": int(len(s)), "coverage": len(s) / len(te) if len(te) else float("nan"),
                     "arms": arms(s.rr_ref, s[col]), "within3": within / len(s) if len(s) else float("nan"),
                     "within3_ci": metrics.wilson(within, len(s)), **ba}
    r, g = out["rule"], out["gate"]
    out["gate_kept"] = bool(g["arms"] < r["arms"] and g["coverage"] >= MIN_COVERAGE_KEPT * r["coverage"])
    shipped = g if out["gate_kept"] else r
    out["primary_met"] = bool(shipped["arms"] <= ARMS_LIMIT)
    low = te.low_rr_alarm == 1
    out["low_rr_alarm_windows"] = int(low.sum())
    out["low_rr_alarm_windows_ref_ge_10"] = int((low & (te.rr_ref >= 10)).sum())
    out["low_rr_windows_ref_lt_8"] = int((te.rr_ref < 8).sum())
    out["rr_unavailable_fraction"] = float(te.rr_unavailable_alarm.mean()) if len(te) else float("nan")
    return out

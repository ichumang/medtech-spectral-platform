# Predetermined change control plan (outline)

Following the structure of FDA's final PCCP guidance for AI-enabled device
software functions (description of modifications, modification protocol,
impact assessment) and usable as input for a change plan under the EU AI
Act. Covers the three models; everything outside this plan is a new
design change under the normal process.

## Planned modifications

| Model | May change | May not change |
|---|---|---|
| resp-sqi-gate | retraining on additional PPG data from the intended population; threshold | features and their code; the fusion rules; alarm limits and timing; the rule that the gate only withholds |
| radar-breathing-absent | retraining on recorded radar data; threshold | features; `ApneaMonitor` delay, reset and motion rules |
| bruit-stenosis | retraining on recorded fistula sounds; threshold | features; quality gate limits; the patient decision rule |

## Modification protocol

1. **Data:** new data are split by patient before use; test patients are
   never used for training or threshold choice; data lineage (source,
   version, inclusion criteria) recorded in the model file's `meta`.
2. **Features:** computed with the released Java code via `*Cli features`;
   a feature-code change is outside this plan.
3. **Training:** the pipeline in the private core, fixed hyperparameters,
   grouped cross-validation, threshold rule as in the model card.
4. **Acceptance on held-out patients, all required:**
   - App A: ARMS <= 3/min of shown rates; not worse than the released
     version; coverage >= 70 % of the fusion rule alone.
   - App B: >= 95 % of apneas alarmed within 10-25 s; false alarms per hour
     not above the released version.
   - App C: patient-level sensitivity not below the released version and
     its 95 % lower confidence bound >= 85 %.
5. **Verification:** full `make all`; Java = scikit-learn equivalence;
   trace without failures; new SHA-256 in the registry.
6. **Release:** new model version, model card and results page; previous
   version kept for rollback.

## Impact assessment

Each retraining is compared with the released model on the same held-out
patients (decision changes per patient, alarm changes per recording) and
reviewed against the hazards H-G1..H-G4 and the app-specific hazards in
[../regulatory/risk-management.md](../regulatory/risk-management.md).
Subgroup results (e.g. low perfusion, arrhythmia for App A) are reported
where the data allow it.

# Risk management (ISO 14971 excerpt) 

Software-related hazards, their controls and the evidence that the
controls work. Severity is qualitative. Probabilities of occurrence are not
estimated here: with simulated data (B, C) and no ward data (A) any number
would be invented; they come from the clinical evaluation and the field.
"Open" marks a control whose effectiveness is not yet shown.

## Common to all products (incl. machine-learning hazards)

| ID | Hazardous situation | Risk control | Evidence |
|---|---|---|---|
| H-G1 | Wrong or altered model file used | registry with SHA-256, refusal on mismatch | AI-01 |
| H-G2 | Model fed features in another order after an update | feature names and order checked at load | AI-02 |
| H-G3 | Model behaves differently in the device than in training (train/serve skew) | training features computed by the product's Java code; Java = scikit-learn to 1e-12 | AI-04 |
| H-G4 | Non-finite signal values reach a model | non-finite feature gives "not assessable", never a probability | AI-03 |
| H-G5 | Numerical fault in the spectral engine | DFT oracle, Parseval, golden vectors vs NumPy/SciPy, mutation check | ENG-01..12 |
| H-G6 | Monitor stops on unexpected input (prototype failed at N = 1024 and hung at N = 0) | input validation with exceptions, no exit, no hang | ENG-04, FR-02, FR-03 |

## App A: ward respiratory monitor

| ID | Hazardous situation | Severity | Risk control | Evidence |
|---|---|---|---|---|
| H-A1 | Normal rate shown while breathing is depressed, LOW_RR missed | critical | three estimates must agree within 4/min; beat count cross-checked with the spectral pulse rate; beat-shape floor; band-edge maxima rejected; the gate can only withhold | RSP-01, RSP-02; on real data open (RSP-05) |
| H-A2 | False LOW_RR alarms, alarm fatigue | serious | two consecutive windows; same agreement rules; the variant that produced wrong low rates on the synthetic grid was dropped | RSP-02, RSP-03; field rate open (RSP-05 reports LOW_RR windows with a reference >= 10/min) |
| H-A3 | Breathing faster than half the pulse rate aliases to a lower rate | serious | not detectable from beat-sampled modulations; intended population and instructions; residual risk | characterised, not controlled |
| H-A4 | No rate for a long time (sensor off, motion) unnoticed | serious | RR_UNAVAILABLE after 60 s; FHIR output without value plus dataAbsentReason | RSP-03, FHIR-01 |
| H-A5 | Central apnea gives no rate instead of zero; only the technical alarm follows | critical | not intended for apnea monitoring; host oximeter's SpO2 alarms required by the instructions | labelling; residual risk |
| H-A6 | Gate trained on intensive-care data generalises poorly to ward patients | serious | gate cannot change a rate; acceptance criteria on held-out subjects; ward data set before release | RSP-04; open |

## App B: neonatal radar apnea monitor

| ID | Hazardous situation | Severity | Risk control | Evidence |
|---|---|---|---|---|
| H-B1 | Apnea not alarmed because the tracked range bin jumps to noise when the chest stops moving | critical | bin tracking with hysteresis (switch only for 4x the variance) | RAD-03; simulated test set 54 of 54 apneas alarmed |
| H-B2 | Alarm comes too late | critical | deterministic delay of 15 s, checked against training data by the pipeline | RAD-01; simulated latency median 18 s, max 19 s |
| H-B3 | Alarms during benign pauses, alarm fatigue | serious | delay longer than benign pauses; two breathing seconds reset | RAD-01; 0 alarms in 43 simulated pauses |
| H-B4 | Motion hides breathing | serious | motion freezes the apnea count; technical alarm after 30 s | RAD-01 |
| H-B5 | Inaccurate heart rate shown | serious | heart rate not displayed (simulated MAE 30/min) | results/radar.md |
| H-B6 | Another person near the cot is tracked instead of the infant | critical | range gate 0.15-1.0 m | open: needs hardware tests |

## App C: fistula bruit screening

| ID | Hazardous situation | Severity | Risk control | Evidence |
|---|---|---|---|---|
| H-C1 | Stenosis missed, no referral, access thromboses | serious | threshold set for 97 % out-of-fold sensitivity; refer if any site is positive | BRU-03; simulated patients 22 of 22 referred |
| H-C2 | Patient cleared with a site not assessed | serious | cleared only if all three sites were assessed negative | BRU-03 |
| H-C3 | Handling noise classified as bruit | serious | quality gate sends the recording back | BRU-01; 32 of 32 simulated noisy recordings caught |
| H-C4 | Wrong sample rate or truncated file analysed | serious | refused with an error | BRU-01 |
| H-C5 | High-flow fistula without stenosis referred | minor | accepted: an extra ultrasound | simulated patient specificity 90 % |
| H-C6 | Result taken as a diagnosis | serious | labelling: screening aid, decision stays with the clinician | labelling |

# Model cards

All models run in the Java runtime (`ai/`), are loaded only through
`models/registry.json` with a SHA-256 check, and receive features computed
by the product's Java code. Model files stay in the private core.

## bruit-stenosis 1.0.0 (App C)

- **Task:** probability that a 4 s fistula recording comes from a site
  with a stenosis of 50 % or more.
- **Model:** standardisation + logistic regression (7 inputs: spectral
  centroid and 95 % roll-off of systole, high/low band ratio, systolic/
  diastolic ratio, spectral flatness, recording site).
- **Data:** simulated recordings only; 419 recordings of 167 training
  patients that passed the quality gate. Test patients never seen.
- **Threshold rule:** highest threshold with out-of-fold sensitivity >= 0.97
  (screening: a missed stenosis costs more than an extra ultrasound);
  result 0.271.
- **Out-of-fold (5 folds grouped by patient):** AUC 0.996, sensitivity
  0.971, specificity 0.954. Held-out results: [../results/bruit.md](../results/bruit.md).
- **Limits:** the signal model is a simplification; no real recordings
  were used; performance on real fistulas is unknown.

## radar-breathing-absent 1.0.0 (App B)

- **Task:** probability that breathing was absent during the whole last
  6 s, per second of radar data.
- **Model:** gradient-boosted trees, 150 trees of depth 3 (6 inputs from
  the last 8 s: breathing-band power, RMS, motion-band power and target
  power, each in dB against the median of the previous 60 s, plus the
  spectral concentration of the breathing peak and the displacement
  range).
- **Data:** simulated recordings only; 7483 training seconds without
  motion and with an unambiguous label.
- **Threshold:** 0.5; the alarm delay (15 s) is the setting that met
  >= 95 % detection with the fewest false alarms on training data, and the
  pipeline stops if the data point to another value.
- **Out-of-fold:** AUC 0.9999, sensitivity 0.998, specificity 0.997 -
  high because the simulation separates the classes cleanly. Held-out:
  [../results/radar.md](../results/radar.md).
- **Limits:** simulated infants and radar; real clutter, posture changes,
  multiple persons and breathing patterns of preterm infants are not
  represented.

## resp-sqi-gate (App A) - not trained yet

- **Task:** probability that a fused breathing rate is within 3/min of the
  annotated reference; rates below the threshold are withheld.
- **Model:** gradient-boosted trees, 100 trees of depth 2 (12 inputs:
  spectral concentration and entropy of each modulation, spread of the
  three rates, pulse rate and its ratio to the spectral pulse rate, beat
  interval and amplitude variability, beat-shape correlation).
- **Data:** BIDMC training subjects (37 of 53); grouped 5-fold
  cross-validation by subject.
- **Threshold rule:** lowest threshold whose out-of-fold accepted windows
  have an ARMS <= 3/min (most coverage under that limit).
- **Release rule, fixed in advance:** kept only if it lowers the ARMS of
  the fusion rule alone on the test subjects while keeping >= 70 % of its
  coverage; otherwise the product ships without the gate.
- **Status:** pipeline and runtime tested on synthetic files in the BIDMC
  layout (RSP-04); the BIDMC recordings were not available in this
  environment, so no model exists and no result is claimed (RSP-05 open).

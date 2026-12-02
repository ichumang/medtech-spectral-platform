# Architecture

One spectral-analysis core, three monitoring and screening products on top.

```
 App A  apps/respiration   PPG -> breathing rate, LOW_RR / RR_UNAVAILABLE      (private)
 App B  apps/radar         60 GHz radar -> breathing, apnea alarm               (private)
 App C  apps/bruit         stethoscope -> refer / no referral / repeat          (private)
          |   quality rules, alarm state machines, decision rules (deterministic)
          | 
 ai/      model runtime: registry with SHA-256, feature-order check, logistic and tree ensembles
 fhir/    FHIR R4 Observation output
 engine/  FFT (radix-2 + Bluestein), real FFT, windows, Welch/periodogram/STFT, peaks, filters
 io/      JSON, WAV
 ---------------------------------------------------------------------------------------------
 python/  simulation, training, model export, evaluation, cross-checks   (offline, never in the runtime)
```

The Java tree is the product; Python is the factory around it. Each app has
a CLI (`cli/*Cli`) that runs the product code over a set of recordings, so
training and evaluation use the same code path as the device.

## Design decisions

**1. No third-party code in the Java runtime.** Each library would be SOUP
(IEC 62304): its own requirements, risk analysis, version control and
anomaly watch. What the products need - an FFT, a JSON reader, a tree
evaluator - is small enough to own and test properly, including a mutation
check on the engine. JaCoCo is used at test time only (SHA-256 pinned);
NumPy, SciPy, pandas and scikit-learn run only offline. See
[sbom.cdx.json](sbom.cdx.json).

**2. Train in Python, run in Java, features only from Java.** The features
a model is trained on are computed by the product's Java code (`*Cli
features`), not re-implemented in Python, so training and runtime cannot
drift apart (no train/serve skew). Models are exported to a small JSON
format; a test checks that Java and scikit-learn give the same probability
to 1e-12.

**3. Models are configuration with integrity checks.** The runtime loads a
model only through the registry: wrong SHA-256 is a `SecurityException`,
a feature list that differs in name or order is refused, a non-finite
feature gives "not assessable" instead of a probability.

**4. The AI advises; deterministic code alarms.**
- App A: the learned quality gate can only withhold a rate. Alarms come
  from fixed rules on the accepted rates, and 60 s without an accepted rate
  raises RR_UNAVAILABLE, so withholding can never silence the monitor.
- App B: the classifier only says whether breathing is absent in the last
  seconds. Delay, hysteresis and motion handling sit in a state machine
  (`ApneaMonitor`); the delay constant is checked against the training data
  by the pipeline, which fails if the data point to another value.
- App C: per recording the model gives a probability; the patient decision
  is a fixed rule - refer if any site is positive, clear only if all three
  sites were assessed.

**5. No number rather than a wrong number.** Quality rules run before any
model: agreement of three independent breathing estimates, a beat count
cross-checked against the spectral pulse rate and a beat-shape check (A);
motion detection and target tracking (B); artefact, periodicity and SNR
limits that send a recording back for repetition (C). Where a design choice
traded coverage against wrong outputs, the trade is documented in the code
and decided for fewer wrong outputs (example: beat spacing in
`PpgRespiration`).

**6. Evidence is generated, not written.** Result pages are written by the
pipelines from per-recording outputs (`data/*.csv`); a test recomputes the
published numbers from those files; the traceability matrix is generated
from the test logs.

## Interfaces

- Input: PPG at 125 Hz in 32 s windows every 8 s (A); radar I/Q frames,
  32 samples per chirp at 20 frames/s (B); 16-bit mono WAV at 8 kHz, 4 s per
  site (C).
- Output: rates and alarm states per window or second; FHIR R4 Observations
  for rates (`fhir/VitalSignObservation`), with `dataAbsentReason` when a
  rate is withheld.
- Models: `models/registry.json` + one JSON file per model (private).

## Verification

| Layer | How it is verified |
|---|---|
| Engine | direct DFT oracle, Parseval, round trips, known transforms; golden vectors checked against NumPy/SciPy; mutation check (all injected faults must be caught); JaCoCo coverage |
| Prototype | original class run unchanged; each review finding pinned by a test |
| AI runtime | hash and feature-order refusal, probability arithmetic, Java = scikit-learn to 1e-12 |
| Apps | requirement-tagged tests on synthetic signals; pipelines on held-out data with acceptance criteria fixed before evaluation |

Requirement IDs and the generated trace: [requirements.md](requirements.md),
[results/trace.md](results/trace.md).

## Public and private parts

The public repository holds the engine, model runtime, FHIR output, the
original prototype, all verification tooling, the documentation, the
per-recording results and the evaluation code that turns them into the
published numbers. The application algorithms, simulators, training
scripts and trained models stay in the private core. The public CI builds
and tests everything it contains; requirements verified only in the core
are marked as such in its trace.

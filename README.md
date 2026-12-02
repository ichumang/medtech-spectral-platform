# medtech-spectral-platform

[![verify](https://github.com/ichumang/medtech-spectral-platform/actions/workflows/ci.yml/badge.svg)](https://github.com/ichumang/medtech-spectral-platform/actions/workflows/ci.yml)

Spectral-analysis platform behind three AI-assisted patient-monitoring and 
screening products, built the way a regulated medical software project is
built: a Java 21 runtime without third-party libraries, Python only for
offline work, requirement-tagged tests, a generated traceability matrix,
risk management and AI documentation along IEC 62304, ISO 14971 and the
EU AI Act.

**This repository is the public part.** It contains the spectral engine,
the model runtime, the FHIR output, the original prototype the engine grew
from, all verification tooling, the documentation and the per-recording
results behind every published number. The application algorithms,
simulators, training code and trained models are in a private repository;
requirements verified only there are marked *core* in the
[trace](docs/results/trace.md).

## Products built on it

- **A - Ward respiratory monitor:** breathing rate from the finger PPG of
  a pulse oximeter, LOW_RR and RR_UNAVAILABLE alarms; for patients on
  opioids on general wards.
- **B - Neonatal contactless apnea monitor:** breathing and apnea from a
  60 GHz radar above the cot, no electrodes on the skin.
- **C - Fistula bruit screening:** three stethoscope recordings over a
  dialysis access; refer for ultrasound, clear, or repeat.

Status: B and C are verified on held-out simulated data
([radar](docs/results/radar.md), [bruit](docs/results/bruit.md)); A is
verified on synthetic signals, its evaluation on real recordings (BIDMC,
PhysioNet) is prepared but not run yet. None of this shows clinical
accuracy. Details: [docs/regulatory/intended-use.md](docs/regulatory/intended-use.md).

## What is here

```
java/legacy/fftcta/       the original radix-2 FFT prototype, unchanged
java/.../engine/          FFT (radix-2 + Bluestein), real FFT, windows, Welch/STFT, peaks, filters
java/.../ai/              model runtime: SHA-256 registry, feature-order check, logistic + tree ensembles
java/.../fhir/            FHIR R4 vital-sign Observations
java/src/test/            requirement-tagged tests, incl. the prototype characterisation
python/spectralmed/       model export, metrics, evaluation protocols
python/tests/             NumPy/SciPy cross-checks, Java = scikit-learn, published results recomputed
data/                     per-recording / per-second outputs of the private pipelines
docs/                     architecture, requirements, prototype review, regulatory, AI, results
tools/                    trace, SBOM, mutation check, coverage
```

## Verify

JDK 21, Python 3.13, `pip install -r python/requirements.txt`, then

```
make all
```

runs the Java tests, JaCoCo coverage, golden vectors checked against
NumPy and SciPy, a mutation check of the engine (every injected fault must
fail a test), the Python tests - including the recomputation of all
published results from `data/*.csv` - the SBOM and the trace. CI runs the
same on every push.

## Start reading

1. [Prototype review](docs/prototype-review.md) - what was right and wrong
   in the original FFT, each finding pinned by a test.
2. [Architecture](docs/architecture.md) - why no third-party runtime code,
   why the AI cannot silence an alarm, how train/serve skew is avoided.
3. [Risk management](docs/regulatory/risk-management.md) and
   [model cards](docs/ai/model-cards.md).
4. [Trace](docs/results/trace.md) - every requirement, its tests, where
   it is verified.

Not a medical device; not for clinical use. Developed with AI coding
assistance. MIT licence.

# Software requirements

Each requirement is verified by tests that carry its ID (`@Test(req = ...)` in
Java, `@pytest.mark.req(...)` in Python). `tools/trace.py` turns the test logs
into [results/trace.md](results/trace.md); a requirement without passing
evidence fails the build, unless it is marked *review finding* or *open*. 

## Spectral engine

- **ENG-01** The forward transform equals the direct DFT for every length N >= 1 (radix-2 for powers of two, Bluestein otherwise), to rounding error; Parseval holds up to N = 2^20.
- **ENG-02** The inverse transform restores the input, for powers of two and other lengths, up to 65 536 and 50 000 samples.
- **ENG-03** A transform plan is immutable and can be shared between threads; no plan performs I/O, and a power-of-two plan allocates no memory per transform (other lengths use two work arrays per call).
- **ENG-04** Invalid input (null, length mismatch, non-finite values, N < 1 or N > 2^26) is rejected with an exception; the engine never ends the process, hangs or prints.
- **ENG-05** The real-input transform equals the one-sided bins of the complex transform.
- **ENG-06** Rectangular, Hann, Hamming and Blackman-Harris windows (periodic and symmetric), their coherent gain and equivalent noise bandwidth match their definitions.
- **ENG-07** Welch PSD and periodogram are one-sided power spectral densities scaled like scipy.signal.welch; the STFT reads the amplitude of a bin-centred tone.
- **ENG-08** The spectral peak search interpolates to within a tenth of a bin and reports no peak for a silent or empty band.
- **ENG-09** The zero-phase band-pass keeps shape and phase in the pass band.
- **ENG-10** Phase unwrapping and linear resampling are exact on test signals.
- **ENG-11** Golden vectors written by the Java engine agree with numpy.fft, scipy.signal.welch and scipy.signal windows.
- **ENG-12** Every fault that the mutation check injects into the engine makes at least one test fail.

## Prototype findings

Regression evidence for [prototype-review.md](prototype-review.md): each test runs the original class unchanged, or shows that the engine no longer has the defect.

- **FR-01** The prototype is correct for its own test case: the results printed in its report for N = 8 and 16 are reproduced, and equal the engine's to 1e-12.
- **FR-02** The prototype fails at N = 1024 although its buffers hold 1024 samples; the engine works far beyond.
- **FR-03** The prototype accepts only powers of two (and exits otherwise) and hangs for N = 0; the engine handles every N >= 1 and rejects N = 0.
- **FR-04** The prototype recomputes the twiddle factors in every stage; the engine computes them once per plan, and a power-of-two transform allocates nothing.
- **FR-05** The prototype prints inside the computation, one line per butterfly; the engine prints nothing.
- **FR-06** The prototype keeps the transform state in mutable fields stepped from outside; one engine plan gives identical results across threads.
- **FR-07** The prototype mixes test signal, sample rate and algorithm in one class, with non-standard naming and dead code (review finding, addressed by the package structure).
- **FR-08** The prototype has no inverse transform; the engine has one.
- **FR-09** Three statements of the original report are corrected in the review: power-of-two requirement, "any N by changing one line", accuracy versus resolution (review finding).
- **FR-10** The prototype's test tones sit exactly on FFT bins, which hides spectral leakage; the engine's windows suppress leakage of off-bin tones.

## AI runtime and interoperability

- **AI-01** A model file is used only if its SHA-256 matches the registry entry; malformed model JSON is rejected.
- **AI-02** A model is used only with the feature names, in the order, it was trained on.
- **AI-03** Logistic and gradient-boosted tree models compute the expected probabilities; a non-finite feature gives "not assessable" (NaN), never a probability.
- **AI-04** A scikit-learn model exported to the platform format gives the same probabilities in Java (difference below 1e-12).
- **FHIR-01** Rates are output as FHIR R4 Observations (vital-signs, LOINC 9279-1 or 8867-4, UCUM /min); a rate withheld by a quality gate is sent without a value and with a dataAbsentReason.

## App A: ward respiratory monitor

- **RSP-01** Each of the three respiratory modulations of the PPG, and their fusion, give the breathing rate within 1/min (6-30/min at a pulse of 75/min).
- **RSP-02** No wrong rate: on a synthetic grid (pulse 45-130/min, breathing 5-40/min, diastolic wave up to 80 % of the systolic) every reported rate is within 1/min of the truth and at least 85 % of windows report one; noise, breathing below the search band and sample dropouts give no rate.
- **RSP-03** LOW_RR after two consecutive accepted windows below 8/min; RR_UNAVAILABLE at the latest one window after 60 s without an accepted rate; no rate is shown while it is active.
- **RSP-04** Recordings in the BIDMC CSV layout are read with both annotators' breaths; training and report run end to end; the quality gate only withholds rates, it never changes one.
- **RSP-05** On the BIDMC test subjects the shipped configuration meets the acceptance criteria fixed in python/scripts/resp_pipeline.py (open: needs the BIDMC recordings).

## App B: neonatal radar breathing and apnea monitor

- **RAD-01** Apnea alarm after 15 s without breathing; one misread second does not reset the count, two breathing seconds do; the alarm clears after 3 breathing seconds; motion freezes the count and raises a technical alarm after 30 s.
- **RAD-02** Breathing rate and target range are measured from a simulated chest displacement.
- **RAD-03** The tracked range bin stays on the chest during an apnea instead of jumping to a noise bin.

## App C: fistula bruit screening

- **BRU-01** Only 8 kHz recordings of at least 2 s are analysed; recordings with handling noise are sent back for repetition, not classified.
- **BRU-02** A stenosis-like high-frequency systolic component raises the pitch features the model uses.
- **BRU-03** A patient is referred if any site is positive and cleared only if all three sites were assessed negative; otherwise a repeat recording is requested.

## Verification

- **VER-01** The published results (docs/results/*.json) are recomputed from the published per-item outputs (data/*.csv).

# Review of the FFTcta prototype

The platform grew out of a single-class radix-2 Cooley-Tukey FFT in Java
(`java/legacy/fftcta/FFTcta.java`, kept unchanged). Before reusing any of
it in a medical product, the prototype was reviewed like a SOUP candidate:
run as is, measured against a direct DFT, and probed at its limits. Every
finding that can be tested is pinned by a test that runs the original
class through reflection (`LegacyFftctaTest`) or shows the engine without
the defect. IDs refer to [requirements.md](requirements.md).

## What was right
 
**FR-01** The arithmetic is correct. For its test signal (1 kHz and 2 kHz
at 8 kHz sampling) the prototype reproduces the stage outputs printed in
its report for N = 8 and N = 16, and its final spectrum equals the new
engine's to 1e-12. The engine keeps its separate real/imaginary arrays,
the iterative decimation-in-time stages and the bit-reversed input order,
so the prototype stays a readable reference for the engine's core loop.

## What had to change

**FR-02 Size limit below its own buffers.** Buffers hold 1024 samples, but
N = 1024 throws `ArrayIndexOutOfBoundsException`: the twiddle table has 512
entries and the last stage writes 1024. N = 512 works. The engine sizes
everything from N (up to 2^26); Parseval is checked up to 2^20.

**FR-03 Lengths.** Only powers of two are accepted; any other N ends the
program with `System.exit(1)`, and N = 0 never returns (the power-of-two
loop divides 0 forever). Recordings do not come in powers of two. The
engine takes every N >= 1 (Bluestein's chirp-z for the others) and rejects
invalid input with an exception the caller can handle.

**FR-04 Work inside the transform.** The twiddle factors are recomputed
with `cos`/`sin` in every stage and `Math.pow` runs in the inner loop. The
engine computes twiddles and bit-reversal once per plan; a power-of-two
transform allocates nothing (measured with the JVM's per-thread allocation
counter: under 4 KB for 2000 transforms of 1024 points, i.e. noise).

**FR-05 Console output in the computation.** Every butterfly prints its
indices and every stage prints a table: more than 1000 lines for N = 256.
In a monitor that analyses a window every few seconds this is a timing and
availability hazard. The engine performs no I/O.

**FR-06 State.** Input, output and stage counter live in mutable fields,
and `main` steps the stages from outside. One object cannot serve two
callers. An engine plan is immutable; one plan used from several threads
gives identical results.

**FR-07 Structure (review finding).** Test signal, sample rate and
algorithm sit in one class; method names start with capitals; commented-out
code and an IDE "TODO" stub remain. The platform separates the engine,
model runtime and applications into packages; naming follows the Java
conventions.

**FR-08 No inverse.** The prototype only transforms forwards; filtering in
the frequency domain needs the inverse. The engine has one; round trips are
checked up to 65 536 samples.

**FR-09 Statements in the report (review finding).** Three statements are
corrected:
- "The FFT requires N to be a power of 2": only the radix-2 form does
  (FR-03).
- "The FFT can be calculated for any value of N just by changing a single
  line of code": not beyond 512, not for other lengths, not for 0 (FR-02,
  FR-03).
- "The accuracy of the FFT can be increased by increasing the frequency
  resolution ... by increasing N": the transform is exact to rounding for
  any N; frequency resolution comes from the observation time (N / fs), and
  zero-padding only interpolates the spectrum. What limits accuracy on real
  signals is leakage and noise (FR-10).

**FR-10 A test signal that hides leakage.** At 8 kHz with N = 8, 1 kHz and
2 kHz fall exactly on bins, so the spectrum shows two clean lines. A tone
between bins smears over the whole spectrum. Real breathing, pulse or bruit
frequencies are never bin-centred, so the engine provides windows with
their coherent gain and equivalent noise bandwidth, a Welch PSD and peak
interpolation; the test shows the window suppressing the leakage the
prototype's signal could not show.

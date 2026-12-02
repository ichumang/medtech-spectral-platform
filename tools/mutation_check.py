"""Mutation check of the spectral engine: injects one fault at a time into
a copy of the sources, rebuilds, and runs the engine and legacy tests. Every
mutant must make at least one test fail ("killed"); a surviving mutant is a
gap in the tests and fails this check."""

from __future__ import annotations

import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ENG = "java/src/main/java/io/github/ichumang/spectral/engine/"
MUTANTS = [
    ("FftPlan.java", "double wi = sign * sin[t];", "double wi = -sign * sin[t];", "twiddle sign"),
    ("FftPlan.java", "re[b] = re[a] - tr;", "re[b] = re[a] + tr;", "butterfly difference"),
    ("FftPlan.java", "bitrev[i] = log2 == 0 ? 0 : Integer.reverse(i) >>> (32 - log2);", "bitrev[i] = i;", "no bit reversal"),
    ("FftPlan.java", "double s = 1.0 / n;", "double s = 1.0;", "inverse not scaled"),
    ("FftPlan.java", "long k2 = ((long) k * k) % twoN;", "long k2 = ((long) k * k) % n;", "chirp period"),
    ("FftPlan.java", "bIm[k] = bIm[m - k] = -wIm[k];", "bIm[k] = bIm[m - k] = wIm[k];", "chirp not conjugated"),
    ("RealFft.java", "double oi = -0.5 * (zr[a] - zr[b]);", "double oi = 0.5 * (zr[a] - zr[b]);", "odd part sign"),
    ("RealFft.java", "double wi = -sin[k];", "double wi = sin[k];", "split twiddle sign"),
    ("Windows.java", "int d = periodic ? n : n - 1;", "int d = periodic ? n - 1 : n;", "periodic/symmetric swapped"),
    ("Windows.java", "return w.length * s2 / (s * s);", "return s2 / (s * s);", "ENBW not in bins"),
    ("Spectral.java", "acc[k] *= scale * ((k >= 1 && k <= lastDoubled) ? 2.0 : 1.0);", "acc[k] *= scale;", "one-sided not doubled"),
    ("Spectral.java", "int nseg = (x.length - noverlap) / step;", "int nseg = x.length / step;", "segment count"),
    ("Spectral.java", "double delta = 0.5 * (a - c) / den;", "double delta = 0.5 * (c - a) / den;", "interpolation direction"),
    ("Spectral.java", "seg[i] = (x[off + i] - mean) * window[i];", "seg[i] = x[off + i] * window[i];", "no detrending"),
    ("Signals.java", "offset -= 2.0 * Math.PI * Math.round(d / (2.0 * Math.PI));", "offset -= Math.PI * Math.round(d / (2.0 * Math.PI));", "unwrap step"),
    ("Signals.java", "return 1.0;", "return 0.9;", "pass-band gain"),
    ("Signals.java", "out[i] = y[j] + a * (y[j + 1] - y[j]);", "out[i] = y[j];", "no interpolation"),
]
TESTS = ["io.github.ichumang.spectral.engine.FftTest", "io.github.ichumang.spectral.engine.SpectralTest",
         "io.github.ichumang.spectral.legacy.LegacyFftctaTest"]


def run(cmd: list[str], cwd: Path) -> int:
    return subprocess.run(cmd, cwd=cwd, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=600).returncode


def main() -> int:
    test_src = [str(p) for p in (ROOT / "java/src/test/java").rglob("*.java")]
    legacy = ROOT / "build/classes/legacy"
    killed = 0
    for i, (fname, old, new, what) in enumerate(MUTANTS, 1):
        with tempfile.TemporaryDirectory() as tmp:
            t = Path(tmp)
            shutil.copytree(ROOT / "java/src/main/java", t / "src")
            f = t / "src" / ENG.split("java/src/main/java/")[1] / fname
            text = f.read_text()
            if text.count(old) != 1:
                print(f"M{i:02d} {what}: pattern not found exactly once in {fname}")
                return 1
            f.write_text(text.replace(old, new))
            main_src = [str(p) for p in (t / "src").rglob("*.java")]
            if run(["javac", "--release", "21", "-nowarn", "-d", str(t / "main"), *main_src], t) != 0:
                print(f"M{i:02d} {what}: killed (does not compile)")
                killed += 1
                continue
            run(["javac", "--release", "21", "-nowarn", "-cp", str(t / "main"), "-d", str(t / "test"), *test_src], t)
            cp = f"{t / 'main'}:{legacy}:{t / 'test'}"
            rc = run(["java", "-XX:+UseSerialGC", "-cp", cp, "io.github.ichumang.spectral.testkit.Runner", *TESTS], t)
            status = "killed" if rc != 0 else "SURVIVED"
            killed += rc != 0
            print(f"M{i:02d} {what}: {status}")
    print(f"PASS ENG-12 [ENG-12]: {killed}/{len(MUTANTS)} mutants killed" if killed == len(MUTANTS)
          else f"FAIL ENG-12 [ENG-12]: {killed}/{len(MUTANTS)} mutants killed")
    return 0 if killed == len(MUTANTS) else 1


if __name__ == "__main__":
    sys.exit(main())

package io.github.ichumang.spectral.engine; 

/**
 * One-sided spectrum of a real signal of power-of-two length N via one
 * complex FFT of length N/2 (even samples as real part, odd samples as
 * imaginary part), followed by the usual split step. Returns bins 0..N/2.
 * About half the work of a complex FFT of length N.
 */
public final class RealFft {

    private final int n;
    private final FftPlan half;   // length n/2
    private final double[] cos;   // cos(2 pi k / n), k <= n/2
    private final double[] sin;

    public RealFft(int n) {
        if (n < 2 || !FftPlan.isPowerOfTwo(n)) {
            throw new IllegalArgumentException("RealFft needs a power-of-two length >= 2, got " + n);
        }
        this.n = n;
        this.half = FftPlan.of(n / 2);
        cos = new double[n / 2 + 1];
        sin = new double[n / 2 + 1];
        for (int k = 0; k <= n / 2; k++) {
            double a = 2.0 * Math.PI * k / n;
            cos[k] = Math.cos(a);
            sin[k] = Math.sin(a);
        }
    }

    public int size() {
        return n;
    }

    /**
     * Writes X[0..N/2] of the real input {@code x} (length N) into
     * {@code outRe}/{@code outIm} (length N/2 + 1). {@code x} is not modified.
     */
    public void forward(double[] x, double[] outRe, double[] outIm) {
        if (x == null || x.length != n) {
            throw new IllegalArgumentException("input length must be " + n);
        }
        if (outRe == null || outIm == null || outRe.length != n / 2 + 1 || outIm.length != n / 2 + 1) {
            throw new IllegalArgumentException("output length must be " + (n / 2 + 1));
        }
        int h = n / 2;
        double[] zr = new double[h];
        double[] zi = new double[h];
        for (int k = 0; k < h; k++) {
            zr[k] = x[2 * k];
            zi[k] = x[2 * k + 1];
        }
        half.forward(zr, zi); // also rejects non-finite input
        for (int k = 0; k <= h; k++) {
            int a = k % h;
            int b = (h - k) % h;
            // E = (Z[k] + conj Z[h-k]) / 2, O = (Z[k] - conj Z[h-k]) / (2j)
            double er = 0.5 * (zr[a] + zr[b]);
            double ei = 0.5 * (zi[a] - zi[b]);
            double or = 0.5 * (zi[a] + zi[b]);
            double oi = -0.5 * (zr[a] - zr[b]);
            // X[k] = E + exp(-j 2 pi k / n) * O
            double wr = cos[k];
            double wi = -sin[k];
            outRe[k] = er + wr * or - wi * oi;
            outIm[k] = ei + wr * oi + wi * or;
        }
    }
}

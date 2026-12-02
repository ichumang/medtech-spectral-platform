package io.github.ichumang.spectral.engine;
 
/**
 * Discrete Fourier transform of one fixed length N.
 *
 * <p>Power-of-two lengths use an iterative radix-2 decimation-in-time
 * Cooley-Tukey transform; this keeps the data layout of the original
 * prototype (separate real and imaginary arrays, bit-reversed input order,
 * log2(N) butterfly stages) but computes the bit-reversal permutation and the
 * N/2 twiddle factors once, when the plan is built. Other lengths use
 * Bluestein's chirp-z algorithm on top of a radix-2 plan.
 *
 * <p>A plan is immutable and can be shared between threads. Transforms work in
 * place on caller-owned arrays; power-of-two transforms do not allocate.
 * Invalid input is rejected with {@link IllegalArgumentException}; nothing in
 * this class prints, exits or blocks.
 *
 * <p>Convention: X[k] = sum_n x[n] exp(-j 2 pi k n / N); the inverse is scaled by 1/N.
 */
public final class FftPlan {

    private final int n;
    private final int[] bitrev;        // radix-2 only
    private final double[] cos;        // cos(2 pi k / n), k < n/2, radix-2 only
    private final double[] sin;
    private final Bluestein bluestein; // other lengths

    private FftPlan(int n) {
        this.n = n;
        if (isPowerOfTwo(n)) {
            int log2 = Integer.numberOfTrailingZeros(n);
            bitrev = new int[n];
            for (int i = 0; i < n; i++) {
                bitrev[i] = log2 == 0 ? 0 : Integer.reverse(i) >>> (32 - log2);
            }
            cos = new double[Math.max(1, n / 2)];
            sin = new double[Math.max(1, n / 2)];
            for (int k = 0; k < n / 2; k++) {
                double a = 2.0 * Math.PI * k / n;
                cos[k] = Math.cos(a);
                sin[k] = Math.sin(a);
            }
            bluestein = null;
        } else {
            bitrev = null;
            cos = null;
            sin = null;
            bluestein = new Bluestein(n);
        }
    }

    /** Plan for length {@code n >= 1}. */
    public static FftPlan of(int n) {
        if (n < 1) {
            throw new IllegalArgumentException("FFT length must be >= 1, got " + n);
        }
        if (n > (1 << 26)) {
            throw new IllegalArgumentException("FFT length too large: " + n);
        }
        return new FftPlan(n);
    }

    public int size() {
        return n;
    }

    public boolean isRadix2() {
        return bluestein == null;
    }

    /** In-place forward transform. */
    public void forward(double[] re, double[] im) {
        check(re, im);
        if (bluestein == null) {
            radix2(re, im, -1.0);
        } else {
            bluestein.transform(re, im);
        }
    }

    /** In-place inverse transform, scaled by 1/N. */
    public void inverse(double[] re, double[] im) {
        check(re, im);
        if (bluestein == null) {
            radix2(re, im, +1.0);
        } else {
            // inverse(x) = conj(forward(conj(x)))
            for (int i = 0; i < n; i++) {
                im[i] = -im[i];
            }
            bluestein.transform(re, im);
            for (int i = 0; i < n; i++) {
                im[i] = -im[i];
            }
        }
        double s = 1.0 / n;
        for (int i = 0; i < n; i++) {
            re[i] *= s;
            im[i] *= s;
        }
    }

    /** Radix-2 transform without argument checks; sign -1 forward, +1 inverse (unscaled). */
    void radix2(double[] re, double[] im, double sign) {
        for (int i = 0; i < n; i++) {
            int j = bitrev[i];
            if (j > i) {
                double t = re[i]; re[i] = re[j]; re[j] = t;
                t = im[i]; im[i] = im[j]; im[j] = t;
            }
        }
        for (int len = 2; len <= n; len <<= 1) {
            int half = len >> 1;
            int step = n / len;
            for (int start = 0; start < n; start += len) {
                for (int k = 0, t = 0; k < half; k++, t += step) {
                    double wr = cos[t];
                    double wi = sign * sin[t];
                    int a = start + k;
                    int b = a + half;
                    double tr = wr * re[b] - wi * im[b];
                    double ti = wr * im[b] + wi * re[b];
                    re[b] = re[a] - tr;
                    im[b] = im[a] - ti;
                    re[a] += tr;
                    im[a] += ti;
                }
            }
        }
    }

    private void check(double[] re, double[] im) {
        if (re == null || im == null) {
            throw new IllegalArgumentException("null array");
        }
        if (re.length != n || im.length != n) {
            throw new IllegalArgumentException(
                    "array length " + re.length + "/" + im.length + " does not match plan length " + n);
        }
        for (int i = 0; i < n; i++) {
            if (!Double.isFinite(re[i]) || !Double.isFinite(im[i])) {
                throw new IllegalArgumentException("non-finite sample at index " + i);
            }
        }
    }

    static boolean isPowerOfTwo(int n) {
        return n > 0 && (n & (n - 1)) == 0;
    }

    static int nextPowerOfTwo(int n) {
        int p = 1;
        while (p < n) {
            p <<= 1;
        }
        return p;
    }

    /** Bluestein / chirp-z transform for lengths that are not a power of two. */
    private static final class Bluestein {
        private final int n;
        private final FftPlan conv;        // radix-2, length m >= 2n - 1
        private final double[] wRe, wIm;   // w[k] = exp(-j pi k^2 / n)
        private final double[] bRe, bIm;   // FFT of the conjugate chirp

        Bluestein(int n) {
            this.n = n;
            int m = nextPowerOfTwo(2 * n - 1);
            conv = new FftPlan(m);
            wRe = new double[n];
            wIm = new double[n];
            long twoN = 2L * n;
            for (int k = 0; k < n; k++) {
                long k2 = ((long) k * k) % twoN; // keeps the angle small and exact
                double a = Math.PI * k2 / n;
                wRe[k] = Math.cos(a);
                wIm[k] = -Math.sin(a);
            }
            bRe = new double[m];
            bIm = new double[m];
            bRe[0] = wRe[0];
            bIm[0] = -wIm[0];
            for (int k = 1; k < n; k++) {
                bRe[k] = bRe[m - k] = wRe[k];
                bIm[k] = bIm[m - k] = -wIm[k];
            }
            conv.radix2(bRe, bIm, -1.0);
        }

        void transform(double[] re, double[] im) {
            int m = conv.n;
            double[] aRe = new double[m];
            double[] aIm = new double[m];
            for (int k = 0; k < n; k++) {
                aRe[k] = re[k] * wRe[k] - im[k] * wIm[k];
                aIm[k] = re[k] * wIm[k] + im[k] * wRe[k];
            }
            conv.radix2(aRe, aIm, -1.0);
            for (int k = 0; k < m; k++) {
                double r = aRe[k] * bRe[k] - aIm[k] * bIm[k];
                double i = aRe[k] * bIm[k] + aIm[k] * bRe[k];
                aRe[k] = r;
                aIm[k] = i;
            }
            conv.radix2(aRe, aIm, +1.0);
            double s = 1.0 / m;
            for (int k = 0; k < n; k++) {
                double r = aRe[k] * s;
                double i = aIm[k] * s;
                re[k] = r * wRe[k] - i * wIm[k];
                im[k] = r * wIm[k] + i * wRe[k];
            }
        }
    }
}

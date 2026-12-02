package io.github.ichumang.spectral.engine;

/** 
 * Analysis windows and their scaling constants.
 *
 * <p>"Periodic" windows (DFT-even) are the right choice for spectral
 * analysis with an FFT of the window length; "symmetric" ones for filter
 * design. The prototype used no window, which is exact only when every tone
 * falls on a bin centre, as in its 1 kHz / 2 kHz test signal (finding FR-10).
 */
public final class Windows {

    private Windows() {
    }

    public static double[] rectangular(int n) {
        requireLength(n);
        double[] w = new double[n];
        java.util.Arrays.fill(w, 1.0);
        return w;
    }

    public static double[] hann(int n, boolean periodic) {
        return cosineSum(n, periodic, 0.5, 0.5);
    }

    public static double[] hamming(int n, boolean periodic) {
        return cosineSum(n, periodic, 0.54, 0.46);
    }

    /** 4-term Blackman-Harris, sidelobes about -92 dB. */
    public static double[] blackmanHarris(int n, boolean periodic) {
        return cosineSum(n, periodic, 0.35875, 0.48829, 0.14128, 0.01168);
    }

    private static double[] cosineSum(int n, boolean periodic, double... a) {
        requireLength(n);
        double[] w = new double[n];
        if (n == 1) {
            w[0] = 1.0;
            return w;
        }
        int d = periodic ? n : n - 1;
        for (int i = 0; i < n; i++) {
            double x = 2.0 * Math.PI * i / d;
            double v = 0.0;
            for (int k = 0; k < a.length; k++) {
                v += ((k & 1) == 0 ? 1 : -1) * a[k] * Math.cos(k * x);
            }
            w[i] = v;
        }
        return w;
    }

    /** Sum of the window divided by its length: amplitude of a bin-centred tone. */
    public static double coherentGain(double[] w) {
        double s = 0.0;
        for (double v : w) {
            s += v;
        }
        return s / w.length;
    }

    /** Equivalent noise bandwidth in bins: N * sum(w^2) / sum(w)^2. */
    public static double enbwBins(double[] w) {
        double s = 0.0;
        double s2 = 0.0;
        for (double v : w) {
            s += v;
            s2 += v * v;
        }
        return w.length * s2 / (s * s);
    }

    private static void requireLength(int n) {
        if (n < 1) {
            throw new IllegalArgumentException("window length must be >= 1, got " + n);
        }
    }
}

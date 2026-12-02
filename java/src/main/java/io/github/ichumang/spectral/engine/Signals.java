package io.github.ichumang.spectral.engine; 

/** Time-domain helpers used before and after the spectral steps. */
public final class Signals {

    private Signals() {
    }

    public static double mean(double[] x) {
        double s = 0.0;
        for (double v : x) {
            s += v;
        }
        return x.length == 0 ? Double.NaN : s / x.length;
    }

    public static double std(double[] x) {
        double m = mean(x);
        double s = 0.0;
        for (double v : x) {
            s += (v - m) * (v - m);
        }
        return x.length < 2 ? 0.0 : Math.sqrt(s / (x.length - 1));
    }

    /** Copy of {@code x} with its mean removed. */
    public static double[] removeMean(double[] x) {
        double m = mean(x);
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            y[i] = x[i] - m;
        }
        return y;
    }

    /** Phase unwrapping: removes jumps larger than pi (as numpy.unwrap). */
    public static double[] unwrap(double[] phase) {
        double[] y = new double[phase.length];
        double offset = 0.0;
        for (int i = 0; i < phase.length; i++) {
            if (i > 0) {
                double d = phase[i] - phase[i - 1];
                if (d > Math.PI) {
                    offset -= 2.0 * Math.PI * Math.round(d / (2.0 * Math.PI));
                } else if (d < -Math.PI) {
                    offset += 2.0 * Math.PI * Math.round(-d / (2.0 * Math.PI));
                }
            }
            y[i] = phase[i] + offset;
        }
        return y;
    }

    /**
     * Linear interpolation of the samples (t[i], y[i]) (t strictly increasing)
     * onto n points t0 + i / fs. Points outside [t[0], t[last]] take the end
     * values.
     */
    public static double[] resampleLinear(double[] t, double[] y, double fs, double t0, int n) {
        if (t.length != y.length || t.length < 2 || fs <= 0 || n < 1) {
            throw new IllegalArgumentException("invalid resampling input");
        }
        for (int i = 1; i < t.length; i++) {
            if (!(t[i] > t[i - 1])) {
                throw new IllegalArgumentException("sample times must increase");
            }
        }
        double[] out = new double[n];
        int j = 0;
        for (int i = 0; i < n; i++) {
            double ti = t0 + i / fs;
            if (ti <= t[0]) {
                out[i] = y[0];
            } else if (ti >= t[t.length - 1]) {
                out[i] = y[y.length - 1];
            } else {
                while (t[j + 1] < ti) {
                    j++;
                }
                double a = (ti - t[j]) / (t[j + 1] - t[j]);
                out[i] = y[j] + a * (y[j + 1] - y[j]);
            }
        }
        return out;
    }

    /**
     * Zero-phase band-pass in the frequency domain: the signal is mirrored at
     * both ends, transformed, multiplied by a real gain that is 1 in
     * [lo, hi], falls to 0 with a raised-cosine edge of width
     * {@code transition} Hz, and transformed back. No phase shift, no ringing
     * from a hard edge. {@code lo = 0} gives a low-pass.
     */
    public static double[] bandpassZeroPhase(double[] x, double fs, double lo, double hi, double transition) {
        int len = x.length;
        if (len < 4 || fs <= 0 || lo < 0 || hi <= lo || hi > fs / 2 || transition <= 0) {
            throw new IllegalArgumentException("invalid band-pass parameters");
        }
        int pad = len / 2;
        int total = len + 2 * pad;
        int n = FftPlan.nextPowerOfTwo(total);
        double[] re = new double[n];
        double[] im = new double[n];
        for (int i = 0; i < total; i++) {
            int src = i - pad;
            if (src < 0) {
                src = -src;                 // mirror at the start
            } else if (src >= len) {
                src = 2 * (len - 1) - src;  // mirror at the end
            }
            re[i] = x[Math.max(0, Math.min(len - 1, src))];
        }
        FftPlan plan = FftPlan.of(n);
        plan.forward(re, im);
        for (int k = 0; k < n; k++) {
            double f = (k <= n / 2 ? k : n - k) * fs / n;
            double g = gain(f, lo, hi, transition);
            re[k] *= g;
            im[k] *= g;
        }
        plan.inverse(re, im);
        double[] y = new double[len];
        System.arraycopy(re, pad, y, 0, len);
        return y;
    }

    static double gain(double f, double lo, double hi, double tw) {
        if (f >= lo && f <= hi) {
            return 1.0;
        }
        if (lo > 0 && f < lo && f > lo - tw) {
            return 0.5 * (1.0 - Math.cos(Math.PI * (f - (lo - tw)) / tw));
        }
        if (f > hi && f < hi + tw) {
            return 0.5 * (1.0 + Math.cos(Math.PI * (f - hi) / tw));
        }
        return 0.0;
    }
}

package io.github.ichumang.spectral.engine;
 
/**
 * Power spectral density (periodogram and Welch average, scaled like
 * scipy.signal.welch with scaling="density"), short-time spectra, and the
 * band measures the applications use: interpolated peak, band power,
 * spectral entropy.
 */
public final class Spectral {

    private Spectral() {
    }

    /**
     * One-sided spectrum: frequencies in Hz and power density per Hz.
     * {@code df} is the bin spacing (fs / nfft); {@code resolution} the true
     * resolution of the analysis window (fs / window length), which zero
     * padding does not improve.
     */
    public record Psd(double[] freq, double[] power, double df, double resolution) {
    }

    /**
     * Spectral peak inside a band. {@code frequency} is refined by a parabola
     * through the logarithm of the three bins around the maximum (exact for a
     * Gaussian lobe, close for Hann). {@code concentration} is the share of
     * band power within two resolution cells (the Hann main lobe) of the
     * peak: near 1 for a clean tone, small for noise.
     */
    public record Peak(double frequency, double power, int bin, double concentration) {
        public boolean isValid() {
            return bin >= 0;
        }
    }

    public static final Peak NO_PEAK = new Peak(Double.NaN, 0.0, -1, 0.0);

    /**
     * Welch PSD: segments of {@code window.length} samples overlapping by
     * {@code noverlap}, optional mean removal per segment, window, FFT of
     * length {@code nfft >= window.length}, average of the periodograms.
     */
    public static Psd welch(double[] x, double fs, double[] window, int noverlap, int nfft, boolean detrendMean) {
        int nper = window.length;
        if (x == null || x.length < nper) {
            throw new IllegalArgumentException("signal shorter than one segment");
        }
        if (fs <= 0 || noverlap < 0 || noverlap >= nper || nfft < nper) {
            throw new IllegalArgumentException("invalid Welch parameters");
        }
        int step = nper - noverlap;
        int nseg = (x.length - noverlap) / step;
        int nbins = nfft / 2 + 1;
        double[] acc = new double[nbins];
        double[] seg = new double[nfft];
        double[] re = new double[nbins];
        double[] im = new double[nbins];
        OneSided fft = new OneSided(nfft);
        for (int s = 0; s < nseg; s++) {
            int off = s * step;
            double mean = 0.0;
            if (detrendMean) {
                for (int i = 0; i < nper; i++) {
                    mean += x[off + i];
                }
                mean /= nper;
            }
            java.util.Arrays.fill(seg, 0.0);
            for (int i = 0; i < nper; i++) {
                seg[i] = (x[off + i] - mean) * window[i];
            }
            fft.forward(seg, re, im);
            for (int k = 0; k < nbins; k++) {
                acc[k] += re[k] * re[k] + im[k] * im[k];
            }
        }
        double w2 = 0.0;
        for (double v : window) {
            w2 += v * v;
        }
        double scale = 1.0 / (fs * w2 * nseg);
        double[] freq = new double[nbins];
        double df = fs / nfft;
        int lastDoubled = (nfft % 2 == 0) ? nbins - 2 : nbins - 1;
        for (int k = 0; k < nbins; k++) {
            acc[k] *= scale * ((k >= 1 && k <= lastDoubled) ? 2.0 : 1.0);
            freq[k] = k * df;
        }
        return new Psd(freq, acc, df, fs / nper);
    }

    /** Single windowed periodogram, zero-padded to {@code nfft}. */
    public static Psd periodogram(double[] x, double fs, double[] window, int nfft, boolean detrendMean) {
        if (x.length != window.length) {
            throw new IllegalArgumentException("window length must equal signal length");
        }
        return welch(x, fs, window, 0, nfft, detrendMean);
    }

    /**
     * Magnitude short-time spectrum in amplitude units (a bin-centred
     * sinusoid of amplitude A reads A): frames x (nfft/2 + 1).
     */
    public static double[][] stftMagnitude(double[] x, double[] window, int hop, int nfft) {
        int nper = window.length;
        if (x == null || x.length < nper || hop < 1 || nfft < nper) {
            throw new IllegalArgumentException("invalid STFT parameters");
        }
        int frames = 1 + (x.length - nper) / hop;
        int nbins = nfft / 2 + 1;
        double sumW = 0.0;
        for (double v : window) {
            sumW += v;
        }
        double[][] out = new double[frames][nbins];
        double[] seg = new double[nfft];
        double[] re = new double[nbins];
        double[] im = new double[nbins];
        OneSided fft = new OneSided(nfft);
        for (int f = 0; f < frames; f++) {
            java.util.Arrays.fill(seg, 0.0);
            for (int i = 0; i < nper; i++) {
                seg[i] = x[f * hop + i] * window[i];
            }
            fft.forward(seg, re, im);
            for (int k = 0; k < nbins; k++) {
                boolean edge = k == 0 || (nfft % 2 == 0 && k == nbins - 1);
                out[f][k] = Math.hypot(re[k], im[k]) * (edge ? 1.0 : 2.0) / sumW;
            }
        }
        return out;
    }

    /** Integrated power between {@code lo} and {@code hi} Hz (inclusive bins). */
    public static double bandPower(Psd psd, double lo, double hi) {
        double s = 0.0;
        for (int k = 0; k < psd.freq().length; k++) {
            if (psd.freq()[k] >= lo && psd.freq()[k] <= hi) {
                s += psd.power()[k];
            }
        }
        return s * psd.df();
    }

    /** Shannon entropy of the power distribution in the band, normalised to 0..1. */
    public static double spectralEntropy(Psd psd, double lo, double hi) {
        double total = 0.0;
        int m = 0;
        for (int k = 0; k < psd.freq().length; k++) {
            if (psd.freq()[k] >= lo && psd.freq()[k] <= hi) {
                total += psd.power()[k];
                m++;
            }
        }
        if (m < 2 || total <= 0.0) {
            return 1.0;
        }
        double h = 0.0;
        for (int k = 0; k < psd.freq().length; k++) {
            if (psd.freq()[k] >= lo && psd.freq()[k] <= hi && psd.power()[k] > 0.0) {
                double p = psd.power()[k] / total;
                h -= p * Math.log(p);
            }
        }
        return h / Math.log(m);
    }

    /** Largest peak with {@code lo <= f <= hi}; {@link #NO_PEAK} if the band is empty or silent. */
    public static Peak peak(Psd psd, double lo, double hi) {
        double[] f = psd.freq();
        double[] p = psd.power();
        int best = -1;
        int first = -1;
        int last = -1;
        double total = 0.0;
        for (int k = 0; k < f.length; k++) {
            if (f[k] >= lo && f[k] <= hi) {
                if (first < 0) {
                    first = k;
                }
                last = k;
                total += p[k];
                if (best < 0 || p[k] > p[best]) {
                    best = k;
                }
            }
        }
        if (best < 0 || p[best] <= 0.0) {
            return NO_PEAK;
        }
        double freq = f[best];
        if (best > 0 && best < f.length - 1 && p[best - 1] > 0.0 && p[best + 1] > 0.0) {
            double a = Math.log(p[best - 1]);
            double b = Math.log(p[best]);
            double c = Math.log(p[best + 1]);
            double den = a - 2.0 * b + c;
            if (den < 0.0) {
                double delta = 0.5 * (a - c) / den;
                if (Math.abs(delta) <= 0.5) {
                    freq = (best + delta) * psd.df();
                }
            }
        }
        int half = (int) Math.round(2.0 * psd.resolution() / psd.df());
        double near = 0.0;
        for (int k = Math.max(first, best - half); k <= Math.min(last, best + half); k++) {
            near += p[k];
        }
        return new Peak(freq, p[best], best, total > 0.0 ? near / total : 0.0);
    }

    /** Real-input FFT of length n: RealFft for powers of two, complex plan otherwise. */
    static final class OneSided {
        private final int n;
        private final RealFft real;
        private final FftPlan plan;
        private final double[] bufRe;
        private final double[] bufIm;

        OneSided(int n) {
            this.n = n;
            if (n >= 2 && FftPlan.isPowerOfTwo(n)) {
                real = new RealFft(n);
                plan = null;
                bufRe = null;
                bufIm = null;
            } else {
                real = null;
                plan = FftPlan.of(n);
                bufRe = new double[n];
                bufIm = new double[n];
            }
        }

        void forward(double[] x, double[] outRe, double[] outIm) {
            if (real != null) {
                real.forward(x, outRe, outIm);
                return;
            }
            System.arraycopy(x, 0, bufRe, 0, n);
            java.util.Arrays.fill(bufIm, 0.0);
            plan.forward(bufRe, bufIm);
            System.arraycopy(bufRe, 0, outRe, 0, outRe.length);
            System.arraycopy(bufIm, 0, outIm, 0, outIm.length);
        }
    }
}

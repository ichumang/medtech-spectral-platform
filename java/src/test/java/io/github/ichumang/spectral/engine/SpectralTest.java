package io.github.ichumang.spectral.engine;

import io.github.ichumang.spectral.testkit.Check;
import io.github.ichumang.spectral.testkit.Test;

import java.util.Random;

/** Windows, PSD scaling, peak interpolation, STFT and the time-domain helpers. */
public class SpectralTest {

    @Test(req = {"ENG-06"})
    public void windowConstantsMatchTheory() {
        int n = 256;
        Check.close(0.5, Windows.coherentGain(Windows.hann(n, true)), 1e-12, "Hann coherent gain");
        Check.close(1.5, Windows.enbwBins(Windows.hann(n, true)), 1e-12, "Hann ENBW");
        Check.close(1.36283, Windows.enbwBins(Windows.hamming(n, true)), 1e-5, "Hamming ENBW");
        Check.close(2.00435, Windows.enbwBins(Windows.blackmanHarris(n, true)), 1e-4, "Blackman-Harris ENBW");
        double[] sym = Windows.hann(9, false);
        Check.close(0.0, sym[0], 1e-15, "symmetric Hann starts at 0");
        Check.close(1.0, sym[4], 1e-15, "symmetric Hann peak");
        Check.close(0.0, sym[8], 1e-15, "symmetric Hann ends at 0");
        Check.close(1.0, Windows.rectangular(4)[2], 0, "rectangular");
    }

    @Test(req = {"ENG-06", "FR-10"})
    public void windowSuppressesLeakageTheBinCentredPrototypeSignalHides() {
        double fs = 8000;                 // the prototype's sampling rate
        int n = 64;                       // 125 Hz bins; 1.1 kHz falls between bins
        double[] x = new double[n];
        for (int i = 0; i < n; i++) {
            x[i] = Math.sin(2 * Math.PI * 1100 * i / fs);
        }
        double far = 3000;                // 1.9 kHz away from the tone
        Spectral.Psd rect = Spectral.periodogram(x, fs, Windows.rectangular(n), n, false);
        Spectral.Psd bh = Spectral.periodogram(x, fs, Windows.blackmanHarris(n, true), n, false);
        int k = (int) Math.round(far / rect.df());
        double peakRect = Spectral.peak(rect, 500, 2000).power();
        double peakBh = Spectral.peak(bh, 500, 2000).power();
        double leakRectDb = 10 * Math.log10(rect.power()[k] / peakRect);
        double leakBhDb = 10 * Math.log10(bh.power()[k] / peakBh);
        Check.atLeast(leakRectDb, -45, "rectangular window leaks (dB at 3 kHz)");
        Check.atMost(leakBhDb, -85, "Blackman-Harris leakage (dB at 3 kHz)");
    }

    @Test(req = {"ENG-07"})
    public void psdOfSineIntegratesToItsPower() {
        double fs = 100;
        int len = 6000;
        double amp = 2.0;
        double[] x = new double[len];
        double[] offset = new double[len];
        for (int i = 0; i < len; i++) {
            x[i] = amp * Math.sin(2 * Math.PI * 7.3 * i / fs);
            offset[i] = x[i] + 0.5;                                    // removed by per-segment detrending
        }
        Spectral.Psd p = Spectral.welch(x, fs, Windows.hann(512, true), 256, 512, true);
        Spectral.Psd q = Spectral.welch(offset, fs, Windows.hann(512, true), 256, 512, true);
        Check.close(amp * amp / 2, Spectral.bandPower(p, 6.3, 8.3), 0.01 * amp * amp / 2, "sine power from PSD");
        for (int k = 0; k < p.power().length; k++) {
            Check.close(p.power()[k], q.power()[k], 1e-12, "offset has no effect, bin " + k);
        }
    }

    @Test(req = {"ENG-07"})
    public void psdOfWhiteNoiseIntegratesToItsVariance() {
        Random r = new Random(5);
        double fs = 250;
        double[] x = new double[1 << 17];
        for (int i = 0; i < x.length; i++) {
            x[i] = 3.0 * r.nextGaussian();
        }
        Spectral.Psd p = Spectral.welch(x, fs, Windows.hann(1024, true), 512, 1024, true);
        Check.close(9.0, Spectral.bandPower(p, 0, fs / 2), 0.15, "variance from PSD");
        Check.atLeast(Spectral.spectralEntropy(p, 1, 100), 0.98, "white noise entropy");
    }

    @Test(req = {"ENG-08"})
    public void interpolatedPeakIsWithinATenthOfABin() {
        double fs = 4.0;
        int n = 128;                      // 32 s at 4 Hz, as in the respiration pipeline
        int nfft = 512;
        double df = fs / nfft;
        double worst = 0;
        for (int i = 0; i < 60; i++) {
            double f = 0.15 + i * 0.0091;
            double[] x = new double[n];
            for (int t = 0; t < n; t++) {
                x[t] = Math.cos(2 * Math.PI * f * t / fs + 0.3 * i);
            }
            Spectral.Peak pk = Spectral.peak(Spectral.periodogram(x, fs, Windows.hann(n, true), nfft, true), 0.1, 0.8);
            worst = Math.max(worst, Math.abs(pk.frequency() - f) / df);
            Check.atLeast(pk.concentration(), 0.95, "clean tone concentration");
        }
        Check.atMost(worst, 0.1, "peak frequency error in bins");
    }

    @Test(req = {"ENG-08"})
    public void silentOrEmptyBandHasNoPeak() {
        Spectral.Psd p = Spectral.periodogram(new double[64], 10, Windows.hann(64, true), 64, false);
        Check.isTrue(!Spectral.peak(p, 1, 2).isValid(), "silent band");
        Check.isTrue(!Spectral.peak(p, 20, 30).isValid(), "band above Nyquist");
    }

    @Test(req = {"ENG-07"})
    public void stftReadsAmplitudeOfBinCentredTone() {
        double fs = 8000;
        double[] x = new double[4096];
        for (int i = 0; i < x.length; i++) {
            x[i] = 0.7 * Math.sin(2 * Math.PI * 1000 * i / fs);
        }
        double[][] s = Spectral.stftMagnitude(x, Windows.hann(256, true), 128, 256);
        Check.isTrue(s.length == 1 + (4096 - 256) / 128, "frame count");
        Check.close(0.7, s[10][32], 1e-9, "amplitude at 1 kHz bin");
    }

    @Test(req = {"ENG-09"})
    public void zeroPhaseBandPassKeepsShapeAndPhase() {
        double fs = 125;
        int len = 4000;
        double[] in = new double[len];
        double[] out = new double[len];
        for (int i = 0; i < len; i++) {
            double t = i / fs;
            in[i] = Math.sin(2 * Math.PI * 1.2 * t);
            out[i] = in[i] + 0.8 * Math.sin(2 * Math.PI * 0.05 * t) + 0.5 * Math.sin(2 * Math.PI * 20 * t);
        }
        double[] y = Signals.bandpassZeroPhase(out, fs, 0.5, 8, 0.3);
        double err = 0;
        for (int i = 500; i < len - 500; i++) {
            err = Math.max(err, Math.abs(y[i] - in[i]));
        }
        Check.atMost(err, 0.01, "in-band tone restored without phase shift");
    }

    @Test(req = {"ENG-10"})
    public void unwrapAndResample() {
        for (double slope : new double[] {0.37, -0.41}) {          // rising and falling phase
            double[] wrapped = new double[200];
            double[] truth = new double[200];
            for (int i = 0; i < 200; i++) {
                truth[i] = slope * i - 5;
                wrapped[i] = Math.atan2(Math.sin(truth[i]), Math.cos(truth[i]));
            }
            double[] u = Signals.unwrap(wrapped);
            for (int i = 0; i < 200; i++) {
                Check.close(truth[i] - truth[0] + wrapped[0], u[i], 1e-9, "unwrapped sample " + i + " slope " + slope);
            }
        }
        double[] t = {0.0, 0.7, 1.9, 3.0};
        double[] y = {1.0, 2.4, 4.8, 7.0};              // y = 2 t + 1
        double[] r = Signals.resampleLinear(t, y, 4.0, 0.0, 13);
        for (int i = 0; i < 13; i++) {
            Check.close(2 * (i / 4.0) + 1, r[i], 1e-12, "resampled point " + i);
        }
        Check.throwsType(IllegalArgumentException.class,
                () -> Signals.resampleLinear(new double[] {0, 0}, new double[] {1, 2}, 4, 0, 4), "non-increasing time");
    }
}

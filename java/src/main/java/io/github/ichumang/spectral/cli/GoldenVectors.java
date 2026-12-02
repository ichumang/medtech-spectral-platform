package io.github.ichumang.spectral.cli;
 
import io.github.ichumang.spectral.engine.FftPlan;
import io.github.ichumang.spectral.engine.Spectral;
import io.github.ichumang.spectral.engine.Windows;
import io.github.ichumang.spectral.io.Json;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Writes inputs and engine outputs to a JSON file so that the Python tests
 * can compare the engine with independent implementations (numpy.fft,
 * scipy.signal.welch). Usage: GoldenVectors OUT.json
 */
public final class GoldenVectors {

    public static void main(String[] args) throws Exception {
        Random r = new Random(20261201L);
        Map<String, Object> root = new LinkedHashMap<>();
        List<Object> ffts = new ArrayList<>();
        for (int n : new int[] {1, 2, 3, 8, 15, 16, 31, 100, 128, 360, 1000, 1024, 4096}) {
            double[] re = new double[n];
            double[] im = new double[n];
            for (int k = 0; k < n; k++) {
                re[k] = r.nextGaussian();
                im[k] = r.nextGaussian();
            }
            double[] outRe = re.clone();
            double[] outIm = im.clone();
            FftPlan.of(n).forward(outRe, outIm);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("n", n);
            m.put("re", re);
            m.put("im", im);
            m.put("out_re", outRe);
            m.put("out_im", outIm);
            ffts.add(m);
        }
        root.put("fft", ffts);

        List<Object> welch = new ArrayList<>();
        int[][] cases = {{4000, 256, 128, 256}, {3001, 200, 50, 256}, {1024, 128, 0, 512}};
        double[] fsList = {125.0, 8000.0, 4.0};
        for (int c = 0; c < cases.length; c++) {
            int len = cases[c][0];
            double[] x = new double[len];
            for (int k = 0; k < len; k++) {
                x[k] = Math.sin(0.05 * k) + 0.3 * r.nextGaussian() + 1.5;
            }
            double[] w = Windows.hann(cases[c][1], true);
            Spectral.Psd p = Spectral.welch(x, fsList[c], w, cases[c][2], cases[c][3], true);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("fs", fsList[c]);
            m.put("nperseg", cases[c][1]);
            m.put("noverlap", cases[c][2]);
            m.put("nfft", cases[c][3]);
            m.put("x", x);
            m.put("freq", p.freq());
            m.put("psd", p.power());
            welch.add(m);
        }
        root.put("welch", welch);

        Map<String, Object> win = new LinkedHashMap<>();
        win.put("hann_periodic_64", Windows.hann(64, true));
        win.put("hann_symmetric_65", Windows.hann(65, false));
        win.put("hamming_periodic_64", Windows.hamming(64, true));
        win.put("blackmanharris_periodic_64", Windows.blackmanHarris(64, true));
        root.put("windows", win);

        Files.writeString(Path.of(args[0]), Json.write(root));
    }
}

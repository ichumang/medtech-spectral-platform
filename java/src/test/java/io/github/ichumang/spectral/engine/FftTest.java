package io.github.ichumang.spectral.engine;

import io.github.ichumang.spectral.testkit.Check;
import io.github.ichumang.spectral.testkit.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.management.ManagementFactory;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Transform accuracy, robustness and real-time properties of {@link FftPlan} and {@link RealFft}. */
public class FftTest {

    private static final int[] SIZES = {1, 2, 3, 4, 5, 7, 8, 12, 16, 17, 30, 64, 100, 127, 128, 243, 256, 1000, 1024, 4096};

    static double[][] random(int n, long seed) {
        Random r = new Random(seed);
        double[] re = new double[n];
        double[] im = new double[n];
        for (int i = 0; i < n; i++) {
            re[i] = 2 * r.nextDouble() - 1;
            im[i] = 2 * r.nextDouble() - 1;
        }
        return new double[][] {re, im};
    }

    static double l1(double[][] x) {
        double s = 0;
        for (int i = 0; i < x[0].length; i++) {
            s += Math.hypot(x[0][i], x[1][i]);
        }
        return s;
    }

    @Test(req = {"ENG-01", "FR-03"})
    public void matchesDirectDftForPowerOfTwoAndOtherLengths() {
        for (int n : SIZES) {
            double[][] x = random(n, 1000 + n);
            double[][] ref = Dft.forward(x[0], x[1]);
            double[] re = x[0].clone();
            double[] im = x[1].clone();
            FftPlan.of(n).forward(re, im);
            double err = 0;
            for (int k = 0; k < n; k++) {
                err = Math.max(err, Math.hypot(re[k] - ref[0][k], im[k] - ref[1][k]));
            }
            Check.atMost(err, 1e-12 * l1(x) + 1e-15, "max |FFT - DFT| for N=" + n);
        }
    }

    @Test(req = {"ENG-01"})
    public void knownTransforms() {
        int n = 64;
        double[] re = new double[n];
        double[] im = new double[n];
        re[0] = 1.0;                              // impulse -> flat spectrum
        FftPlan plan = FftPlan.of(n);
        plan.forward(re, im);
        for (int k = 0; k < n; k++) {
            Check.close(1.0, re[k], 1e-15, "impulse re[" + k + "]");
            Check.close(0.0, im[k], 1e-15, "impulse im[" + k + "]");
        }
        for (int i = 0; i < n; i++) {             // cosine on bin 5 -> N/2 at bins 5 and N-5
            re[i] = Math.cos(2 * Math.PI * 5 * i / n);
            im[i] = 0.0;
        }
        plan.forward(re, im);
        for (int k = 0; k < n; k++) {
            double expected = (k == 5 || k == n - 5) ? n / 2.0 : 0.0;
            Check.close(expected, Math.hypot(re[k], im[k]), 1e-12, "cosine bin " + k);
        }
    }

    @Test(req = {"ENG-02", "FR-08"})
    public void inverseRestoresInputUpToLargeSizes() {
        for (int n : new int[] {1, 6, 1024, 50_000, 1 << 16}) {
            double[][] x = random(n, 7 * n);
            double[] re = x[0].clone();
            double[] im = x[1].clone();
            FftPlan plan = FftPlan.of(n);
            plan.forward(re, im);
            plan.inverse(re, im);
            double err = 0;
            for (int i = 0; i < n; i++) {
                err = Math.max(err, Math.max(Math.abs(re[i] - x[0][i]), Math.abs(im[i] - x[1][i])));
            }
            Check.atMost(err, 1e-11, "round-trip error for N=" + n);
        }
    }

    @Test(req = {"ENG-01", "FR-02"})
    public void parsevalHoldsBeyondThePrototypeLimit() {
        for (int n : new int[] {512, 1024, 1 << 20}) {
            double[][] x = random(n, 31 + n);
            double et = 0;
            for (int i = 0; i < n; i++) {
                et += x[0][i] * x[0][i] + x[1][i] * x[1][i];
            }
            double[] re = x[0].clone();
            double[] im = x[1].clone();
            FftPlan.of(n).forward(re, im);
            double ef = 0;
            for (int k = 0; k < n; k++) {
                ef += re[k] * re[k] + im[k] * im[k];
            }
            Check.close(1.0, ef / n / et, 1e-12, "Parseval ratio for N=" + n);
        }
    }

    @Test(req = {"ENG-04", "FR-03"})
    public void invalidInputIsRejectedNotFatal() {
        Check.throwsType(IllegalArgumentException.class, () -> FftPlan.of(0), "N = 0");
        Check.throwsType(IllegalArgumentException.class, () -> FftPlan.of(-8), "N < 0");
        FftPlan p = FftPlan.of(8);
        Check.throwsType(IllegalArgumentException.class, () -> p.forward(new double[8], new double[4]), "length mismatch");
        double[] re = new double[8];
        re[3] = Double.NaN;
        Check.throwsType(IllegalArgumentException.class, () -> p.forward(re, new double[8]), "NaN input");
        double[] inf = new double[8];
        inf[7] = Double.POSITIVE_INFINITY;
        Check.throwsType(IllegalArgumentException.class, () -> p.inverse(new double[8], inf), "infinite input");
        Check.throwsType(IllegalArgumentException.class, () -> new RealFft(12), "RealFft needs power of two");
    }

    @Test(req = {"ENG-03", "FR-06"})
    public void sharedPlanGivesIdenticalResultsAcrossThreads() throws Exception {
        int n = 2048;
        FftPlan plan = FftPlan.of(n);
        double[][][] inputs = new double[64][][];
        double[][][] expected = new double[64][][];
        for (int i = 0; i < inputs.length; i++) {
            inputs[i] = random(n, 500 + i);
            double[] re = inputs[i][0].clone();
            double[] im = inputs[i][1].clone();
            plan.forward(re, im);
            expected[i] = new double[][] {re, im};
        }
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            Future<?>[] f = new Future<?>[4];
            for (int t = 0; t < 4; t++) {
                f[t] = pool.submit(() -> {
                    for (int rep = 0; rep < 20; rep++) {
                        for (int i = 0; i < inputs.length; i++) {
                            double[] re = inputs[i][0].clone();
                            double[] im = inputs[i][1].clone();
                            plan.forward(re, im);
                            if (!java.util.Arrays.equals(re, expected[i][0]) || !java.util.Arrays.equals(im, expected[i][1])) {
                                throw new AssertionError("result differs under concurrent use");
                            }
                        }
                    }
                    return null;
                });
            }
            for (Future<?> x : f) {
                x.get();
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test(req = {"ENG-03", "FR-04", "FR-05"})
    public void radix2TransformAllocatesNothingAndPrintsNothing() {
        int n = 1024;
        FftPlan plan = FftPlan.of(n);
        double[][] x = random(n, 99);
        double[] re = x[0];
        double[] im = x[1];
        for (int i = 0; i < 200; i++) {
            plan.forward(re, im);                 // warm-up (JIT)
            plan.inverse(re, im);
        }
        com.sun.management.ThreadMXBean mx = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long tid = Thread.currentThread().threadId();
        PrintStream old = System.out;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        System.setOut(new PrintStream(out));
        long before = mx.getThreadAllocatedBytes(tid);
        try {
            for (int i = 0; i < 1000; i++) {
                plan.forward(re, im);
                plan.inverse(re, im);
            }
        } finally {
            System.setOut(old);
        }
        long allocated = mx.getThreadAllocatedBytes(tid) - before;
        Check.atMost(allocated, 4096, "bytes allocated by 2000 transforms");
        Check.isTrue(out.size() == 0, "transform wrote to the console");
    }

    @Test(req = {"ENG-05"})
    public void realFftEqualsComplexFftOneSidedBins() {
        for (int n = 2; n <= 4096; n *= 2) {
            double[] x = random(n, 3 * n)[0];
            double[] re = x.clone();
            double[] im = new double[n];
            FftPlan.of(n).forward(re, im);
            double[] rr = new double[n / 2 + 1];
            double[] ri = new double[n / 2 + 1];
            new RealFft(n).forward(x, rr, ri);
            for (int k = 0; k <= n / 2; k++) {
                Check.close(re[k], rr[k], 1e-11, "re bin " + k + " N=" + n);
                Check.close(im[k], ri[k], 1e-11, "im bin " + k + " N=" + n);
            }
        }
    }
}

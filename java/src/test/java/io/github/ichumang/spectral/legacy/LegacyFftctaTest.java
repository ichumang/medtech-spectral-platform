package io.github.ichumang.spectral.legacy;

import io.github.ichumang.spectral.engine.FftPlan;
import io.github.ichumang.spectral.testkit.Check;
import io.github.ichumang.spectral.testkit.Test;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Characterisation of the original prototype class (java/legacy/fftcta),
 * run unchanged: what it computes correctly, and the defects listed in
 * docs/prototype-review.md. Private members are reached by reflection so
 * the original source stays untouched.
 */
public class LegacyFftctaTest {

    /** Final-stage output printed in the report for N = 8 (Re{so}, Im{so}). */
    private static final double[][] REPORT_N8 = {
        {0, 0}, {0, -4}, {1.41421, 1.41421}, {0, 0}, {0, 0}, {0, 0}, {1.41421, -1.41421}, {0, 4}};
    /** Final-stage output printed in the report for N = 16. */
    private static final double[][] REPORT_N16 = {
        {0, 0}, {0, 0}, {0, -8}, {0, 0}, {2.82843, 2.82843}, {0, 0}, {0, 0}, {0, 0},
        {0, 0}, {0, 0}, {0, 0}, {0, 0}, {2.82843, -2.82843}, {0, 0}, {0, 8}, {0, 0}};

    static final class Legacy {
        final Object obj;
        final Class<?> c;

        Legacy() throws Exception {
            c = Class.forName("fftcta.FFTcta");
            obj = quietly(() -> c.getDeclaredConstructor().newInstance());
        }

        void setInput(double[] x) throws Exception {
            Field xx = field("xx");
            double[] buf = (double[]) xx.get(obj);
            System.arraycopy(x, 0, buf, 0, x.length);
            field("N_SAMPLES").setInt(obj, x.length);
        }

        boolean init() throws Exception {
            return (Boolean) call("FfftInit");
        }

        void runStages() throws Exception {
            int stages = field("Nlog2").getInt(obj);
            for (int s = 0; s < stages; s++) {
                call("FftStage", s);
            }
        }

        double[][] output(int n) throws Exception {
            double[] re = (double[]) field("so_re").get(obj);
            double[] im = (double[]) field("so_im").get(obj);
            return new double[][] {java.util.Arrays.copyOf(re, n), java.util.Arrays.copyOf(im, n)};
        }

        Field field(String name) throws Exception {
            Field f = c.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        }

        Object call(String name, Object... args) throws Exception {
            Method m = name.equals("FftStage") ? c.getDeclaredMethod(name, int.class) : c.getDeclaredMethod(name);
            m.setAccessible(true);
            return quietly(() -> m.invoke(obj, args));
        }
    }

    interface Body<T> {
        T run() throws Exception;
    }

    /** Runs {@code body} with System.out discarded; returns its result. */
    static <T> T quietly(Body<T> body) throws Exception {
        PrintStream old = System.out;
        System.setOut(new PrintStream(OutputStream.nullOutputStream()));
        try {
            return body.run();
        } finally {
            System.setOut(old);
        }
    }

    static double[] reportSignal(int n) {
        double[] x = new double[n];
        for (int k = 0; k < n; k++) {
            x[k] = Math.sin(2.0 * Math.PI * 1.0e3 / 8.0e3 * k) + 0.5 * Math.sin(2.0 * Math.PI * 2.0e3 / 8.0e3 * k + Math.PI * 0.75);
        }
        return x;
    }

    static double[][] engine(double[] x) {
        double[] re = x.clone();
        double[] im = new double[x.length];
        FftPlan.of(x.length).forward(re, im);
        return new double[][] {re, im};
    }

    @Test(req = {"FR-01"})
    public void prototypeReproducesItsReportedResultsAndMatchesTheEngine() throws Exception {
        for (double[][] report : new double[][][] {REPORT_N8, REPORT_N16}) {
            int n = report.length;
            Legacy l = new Legacy();
            l.setInput(reportSignal(n));
            Check.isTrue(l.init(), "init N=" + n);
            l.runStages();
            double[][] old = l.output(n);
            double[][] neu = engine(reportSignal(n));
            for (int k = 0; k < n; k++) {
                Check.close(report[k][0], old[0][k], 6e-6, "prototype Re bin " + k + " N=" + n);
                Check.close(report[k][1], old[1][k], 6e-6, "prototype Im bin " + k + " N=" + n);
                Check.close(old[0][k], neu[0][k], 1e-12, "engine Re bin " + k + " N=" + n);
                Check.close(old[1][k], neu[1][k], 1e-12, "engine Im bin " + k + " N=" + n);
            }
        }
    }

    @Test(req = {"FR-02"})
    public void prototypeCrashesAt1024AlthoughItsBuffersHold1024Samples() throws Exception {
        Legacy ok = new Legacy();
        ok.setInput(reportSignal(512));
        Check.isTrue(ok.init(), "init N=512");
        ok.runStages();                                    // 512 still works
        Legacy l = new Legacy();
        l.setInput(reportSignal(1024));
        Check.isTrue(l.init(), "init N=1024");
        Throwable t = null;
        try {
            l.runStages();
        } catch (InvocationTargetException e) {
            t = e.getCause();
        }
        Check.isTrue(t instanceof ArrayIndexOutOfBoundsException,
                "N=1024 overruns the 512-entry twiddle table, got " + t);
    }

    @Test(req = {"FR-03"})
    public void prototypeRejectsNonPowerOfTwoAndHangsOnZero() throws Exception {
        Legacy l = new Legacy();
        l.setInput(reportSignal(12));
        Check.isTrue(!l.init(), "N=12 refused (main() then calls System.exit)");
        Legacy z = new Legacy();
        z.setInput(new double[0]);
        Method init = z.c.getDeclaredMethod("FfftInit");   // prints nothing before its loop
        init.setAccessible(true);
        Thread th = new Thread(() -> {
            try {
                init.invoke(z.obj);                         // no System.out swap here: it would never be undone
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        });
        th.setDaemon(true);                                // the loop never ends; the JVM exits anyway
        th.start();
        th.join(300);
        Check.isTrue(th.isAlive(), "N=0: init should still be looping after 300 ms");
    }

    @Test(req = {"FR-05"})
    public void prototypePrintsInsideTheComputation() throws Exception {
        int n = 256;
        Legacy l = new Legacy();
        l.setInput(reportSignal(n));
        PrintStream old = System.out;
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        System.setOut(new PrintStream(buf));
        try {
            Method init = l.c.getDeclaredMethod("FfftInit");
            init.setAccessible(true);
            init.invoke(l.obj);
            Method stage = l.c.getDeclaredMethod("FftStage", int.class);
            stage.setAccessible(true);
            for (int s = 0; s < 8; s++) {
                stage.invoke(l.obj, s);
            }
        } finally {
            System.setOut(old);
        }
        long lines = buf.toString().lines().count();
        // one line per butterfly, plus twiddle tables and stage dumps
        Check.atLeast(lines, (n / 2) * 8, "console lines written for one N=256 transform");
    }
}

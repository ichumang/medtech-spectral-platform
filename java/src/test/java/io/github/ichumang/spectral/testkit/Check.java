package io.github.ichumang.spectral.testkit;

/** Assertions for the test runner; each failure throws {@link AssertionError}. */
public final class Check {

    private Check() {
    }

    public static void isTrue(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError(what);
        }
    }

    public static void close(double expected, double actual, double tol, String what) {
        if (!(Math.abs(expected - actual) <= tol)) {
            throw new AssertionError(what + ": expected " + expected + ", got " + actual + " (tol " + tol + ")");
        }
    }

    public static void atMost(double actual, double limit, String what) {
        if (!(actual <= limit)) {
            throw new AssertionError(what + ": " + actual + " > " + limit);
        }
    }

    public static void atLeast(double actual, double limit, String what) {
        if (!(actual >= limit)) {
            throw new AssertionError(what + ": " + actual + " < " + limit);
        }
    }

    public static <T extends Throwable> T throwsType(Class<T> type, Runnable r, String what) {
        try {
            r.run();
        } catch (Throwable t) {
            if (type.isInstance(t)) {
                return type.cast(t);
            }
            throw new AssertionError(what + ": expected " + type.getSimpleName() + ", got " + t, t);
        }
        throw new AssertionError(what + ": expected " + type.getSimpleName() + ", nothing thrown");
    }
}

package io.github.ichumang.spectral.testkit;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Comparator;

/**
 * Minimal test runner (the build uses the JDK only). Runs every
 * {@link Test} method of the given classes in name order and prints one
 * line per test: {@code PASS|FAIL <ids> <Class.method>}, read by
 * tools/trace.py. Exit code 1 if any test fails.
 */
public final class Runner {

    public static void main(String[] classNames) throws Exception {
        int passed = 0;
        int failed = 0;
        for (String name : classNames) {
            Class<?> c = Class.forName(name);
            Method[] methods = c.getDeclaredMethods();
            Arrays.sort(methods, Comparator.comparing(Method::getName));
            for (Method m : methods) {
                Test t = m.getAnnotation(Test.class);
                if (t == null) {
                    continue;
                }
                String ids = t.req().length == 0 ? "-" : String.join(",", t.req());
                String id = c.getSimpleName() + "." + m.getName();
                try {
                    Object instance = c.getDeclaredConstructor().newInstance();
                    m.setAccessible(true);
                    m.invoke(instance);
                    System.out.println("PASS " + ids + " " + id);
                    passed++;
                } catch (InvocationTargetException e) {
                    Throwable cause = e.getCause();
                    System.out.println("FAIL " + ids + " " + id + ": " + cause);
                    failed++;
                }
            }
        }
        System.out.println("java tests: " + passed + " passed, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }
}

package io.github.ichumang.spectral.engine;

/**
 * Direct O(N^2) DFT, X[k] = sum x[n] exp(-j 2 pi k n / N), exactly the
 * definition the prototype report starts from. Used as the test oracle for
 * {@link FftPlan}; too slow for production use.
 */ 
public final class Dft {

    private Dft() {
    }

    /** Returns {re, im} of the forward DFT; angles are reduced modulo N for accuracy. */
    public static double[][] forward(double[] re, double[] im) {
        int n = re.length;
        double[] outRe = new double[n];
        double[] outIm = new double[n];
        for (int k = 0; k < n; k++) {
            double sr = 0.0;
            double si = 0.0;
            for (int t = 0; t < n; t++) {
                long kt = ((long) k * t) % n;
                double a = -2.0 * Math.PI * kt / n;
                double c = Math.cos(a);
                double s = Math.sin(a);
                sr += re[t] * c - im[t] * s;
                si += re[t] * s + im[t] * c;
            }
            outRe[k] = sr;
            outIm[k] = si;
        }
        return new double[][] {outRe, outIm};
    }
}

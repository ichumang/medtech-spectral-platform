package io.github.ichumang.spectral.ai;

import java.util.List;

/**
 * A trained binary classifier, loaded from a versioned model file.
 * Inference is plain Java: no ML runtime is shipped with the product.
 */
public interface Model {

    String name();

    String version();

    /** SHA-256 of the model file the model was loaded from (hex). */
    String sha256();

    /** Feature names in the order {@link #probability} expects them. */
    List<String> features();

    /** Decision threshold stored with the model (chosen on training data). */
    double threshold();

    /**
     * Probability of the positive class. Throws {@link IllegalArgumentException}
     * if the vector has the wrong length; returns NaN if any feature is not
     * finite, so the caller can report "not assessable" instead of a guess.
     */
    double probability(double[] x);

    /** Fails if the caller's feature order differs from the model's. */
    default void requireFeatures(List<String> callerFeatures) {
        if (!features().equals(callerFeatures)) {
            throw new IllegalStateException("model " + name() + " " + version() + " expects features "
                    + features() + " but the pipeline provides " + callerFeatures);
        }
    }

    static boolean finite(double[] x) {
        for (double v : x) {
            if (!Double.isFinite(v)) {
                return false;
            }
        }
        return true;
    }

    static double sigmoid(double z) {
        return z >= 0 ? 1.0 / (1.0 + Math.exp(-z)) : Math.exp(z) / (1.0 + Math.exp(z));
    }
}

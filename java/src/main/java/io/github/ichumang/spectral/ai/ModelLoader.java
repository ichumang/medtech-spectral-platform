package io.github.ichumang.spectral.ai;

import io.github.ichumang.spectral.io.Json;

import java.io.IOException;
import java.nio.charset.StandardCharsets; 
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/**
 * Loads model files (schema "spm-model/1") and checks their integrity:
 * the SHA-256 of the file must equal the value recorded in the model
 * registry, otherwise the model is refused. Supported types: "logistic"
 * (standardised logistic regression) and "gbt" (gradient-boosted
 * regression trees on the log-odds, binary).
 */
public final class ModelLoader {

    private ModelLoader() {
    }

    /** Loads {@code file} and refuses it unless its SHA-256 equals {@code expectedSha256}. */
    public static Model load(Path file, String expectedSha256) throws IOException {
        byte[] bytes = Files.readAllBytes(file);
        String sha = sha256(bytes);
        if (!sha.equalsIgnoreCase(expectedSha256)) {
            throw new SecurityException("model file " + file.getFileName() + " has SHA-256 " + sha
                    + ", registry expects " + expectedSha256);
        }
        return parse(new String(bytes, StandardCharsets.UTF_8), sha);
    }

    /** Loads model {@code name} listed in {@code registry} (a JSON file next to the models). */
    public static Model fromRegistry(Path registry, String name) throws IOException {
        Object reg = Json.parse(Files.readString(registry));
        for (Object entry : Json.list(reg, "models")) {
            if (name.equals(Json.str(entry, "name"))) {
                return load(registry.resolveSibling(Json.str(entry, "file")), Json.str(entry, "sha256"));
            }
        }
        throw new IllegalArgumentException("model " + name + " not in registry " + registry);
    }

    static Model parse(String text, String sha) {
        Object m = Json.parse(text);
        if (!"spm-model/1".equals(Json.str(m, "schema"))) {
            throw new IllegalArgumentException("unsupported model schema");
        }
        List<String> features = new ArrayList<>();
        for (Object f : Json.list(m, "features")) {
            features.add((String) f);
        }
        String name = Json.str(m, "name");
        String version = Json.str(m, "version");
        double threshold = Json.num(m, "threshold");
        return switch (Json.str(m, "type")) {
            case "logistic" -> new Logistic(name, version, sha, List.copyOf(features), threshold,
                    Json.doubles(Json.obj(m, "standardize"), "mean"), Json.doubles(Json.obj(m, "standardize"), "scale"),
                    Json.doubles(m, "coef"), Json.num(m, "intercept"));
            case "gbt" -> {
                List<Tree> trees = new ArrayList<>();
                for (Object t : Json.list(m, "trees")) {
                    trees.add(new Tree(ints(Json.doubles(t, "feature")), Json.doubles(t, "threshold"),
                            ints(Json.doubles(t, "left")), ints(Json.doubles(t, "right")), Json.doubles(t, "value")));
                }
                yield new Gbt(name, version, sha, List.copyOf(features), threshold,
                        Json.num(m, "init_logodds"), Json.num(m, "learning_rate"), trees);
            }
            default -> throw new IllegalArgumentException("unknown model type " + Json.str(m, "type"));
        };
    }

    public static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static int[] ints(double[] d) {
        int[] r = new int[d.length];
        for (int i = 0; i < d.length; i++) {
            r[i] = (int) d[i];
        }
        return r;
    }

    record Logistic(String name, String version, String sha256, List<String> features, double threshold,
                    double[] mean, double[] scale, double[] coef, double intercept) implements Model {
        Logistic {
            int n = features.size();
            if (mean.length != n || scale.length != n || coef.length != n) {
                throw new IllegalArgumentException("logistic model arrays do not match " + n + " features");
            }
        }

        @Override
        public double probability(double[] x) {
            if (x.length != coef.length) {
                throw new IllegalArgumentException("expected " + coef.length + " features, got " + x.length);
            }
            if (!Model.finite(x)) {
                return Double.NaN;
            }
            double z = intercept;
            for (int i = 0; i < x.length; i++) {
                z += coef[i] * (x[i] - mean[i]) / scale[i];
            }
            return Model.sigmoid(z);
        }
    }

    /** One regression tree in array form (sklearn layout): left/right = -1 marks a leaf. */
    record Tree(int[] feature, double[] threshold, int[] left, int[] right, double[] value) {
        double eval(double[] x) {
            int node = 0;
            for (int depth = 0; depth < 64; depth++) {
                if (left[node] < 0) {
                    return value[node];
                }
                node = x[feature[node]] <= threshold[node] ? left[node] : right[node];
            }
            throw new IllegalStateException("tree deeper than 64 levels or cyclic");
        }
    }

    record Gbt(String name, String version, String sha256, List<String> features, double threshold,
               double initLogOdds, double learningRate, List<Tree> trees) implements Model {
        Gbt {
            for (Tree t : trees) {
                for (int i = 0; i < t.left().length; i++) {
                    if (t.left()[i] >= 0 && (t.feature()[i] < 0 || t.feature()[i] >= features.size())) {
                        throw new IllegalArgumentException("tree uses feature index " + t.feature()[i]);
                    }
                }
            }
        }

        @Override
        public double probability(double[] x) {
            if (x.length != features.size()) {
                throw new IllegalArgumentException("expected " + features.size() + " features, got " + x.length);
            }
            if (!Model.finite(x)) {
                return Double.NaN;
            }
            double z = initLogOdds;
            for (Tree t : trees) {
                z += learningRate * t.eval(x);
            }
            return Model.sigmoid(z);
        }
    }
}

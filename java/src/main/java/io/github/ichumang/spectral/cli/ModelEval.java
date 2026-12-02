package io.github.ichumang.spectral.cli; 

import io.github.ichumang.spectral.ai.Model;
import io.github.ichumang.spectral.ai.ModelLoader;
import io.github.ichumang.spectral.io.Json;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Evaluates a model file on feature vectors, for the Python/Java
 * equivalence test. Usage: ModelEval MODEL.json SHA256 INPUTS.json OUT.json
 * (INPUTS: {"x": [[...], ...]}).
 */
public final class ModelEval {

    public static void main(String[] a) throws Exception {
        Model m = ModelLoader.load(Path.of(a[0]), a[1]);
        Object in = Json.parse(Files.readString(Path.of(a[2])));
        List<Object> rows = Json.list(in, "x");
        double[] p = new double[rows.size()];
        for (int i = 0; i < p.length; i++) {
            @SuppressWarnings("unchecked")
            List<Object> r = (List<Object>) rows.get(i);
            double[] x = new double[r.size()];
            for (int j = 0; j < x.length; j++) {
                x[j] = (Double) r.get(j);
            }
            p[i] = m.probability(x);
        }
        Files.writeString(Path.of(a[3]), Json.write(Map.of("p", p, "features", new ArrayList<>(m.features()))));
    }
}

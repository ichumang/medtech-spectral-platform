package io.github.ichumang.spectral.ai;

import io.github.ichumang.spectral.fhir.VitalSignObservation;
import io.github.ichumang.spectral.io.Json;
import io.github.ichumang.spectral.testkit.Check;
import io.github.ichumang.spectral.testkit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Model files, integrity, feature schema, JSON and FHIR output. */
public class AiRuntimeTest {

    static final String LOGISTIC = """
        {"schema":"spm-model/1","name":"t","version":"1.0.0","type":"logistic","features":["a","b"],
         "threshold":0.6,"standardize":{"mean":[1.0,-2.0],"scale":[2.0,0.5]},"coef":[0.8,-1.5],"intercept":0.25}""";
    // two stumps on feature 0 and 1
    static final String GBT = """
        {"schema":"spm-model/1","name":"g","version":"2.1.0","type":"gbt","features":["a","b"],"threshold":0.5,
         "init_logodds":-0.4,"learning_rate":0.5,
         "trees":[{"feature":[0,-2,-2],"threshold":[1.5,-2,-2],"left":[1,-1,-1],"right":[2,-1,-1],"value":[0,-1.0,2.0]},
                  {"feature":[1,-2,-2],"threshold":[0.0,-2,-2],"left":[1,-1,-1],"right":[2,-1,-1],"value":[0,0.6,-0.6]}]}""";

    @Test(req = {"AI-03"})
    public void logisticAndTreeModelsComputeTheExpectedProbability() {
        Model lr = ModelLoader.parse(LOGISTIC, "x");
        double z = 0.25 + 0.8 * (3.0 - 1.0) / 2.0 - 1.5 * (-1.0 + 2.0) / 0.5;
        Check.close(1 / (1 + Math.exp(-z)), lr.probability(new double[] {3.0, -1.0}), 1e-15, "logistic");
        Check.close(0.6, lr.threshold(), 0, "threshold kept");
        Model g = ModelLoader.parse(GBT, "x");
        Check.close(1 / (1 + Math.exp(-(-0.4 + 0.5 * 2.0 + 0.5 * 0.6))), g.probability(new double[] {2.0, -1.0}), 1e-15, "gbt");
        Check.isTrue(Double.isNaN(g.probability(new double[] {Double.NaN, 0})), "non-finite feature gives NaN");
        Check.throwsType(IllegalArgumentException.class, () -> g.probability(new double[] {1}), "wrong length");
    }

    @Test(req = {"AI-02"})
    public void featureOrderMismatchIsRefused() {
        Model lr = ModelLoader.parse(LOGISTIC, "x");
        lr.requireFeatures(List.of("a", "b"));
        Check.throwsType(IllegalStateException.class, () -> lr.requireFeatures(List.of("b", "a")), "swapped features");
    }

    @Test(req = {"AI-01"})
    public void modelFileWithWrongHashIsRefusedAndRegistryWorks() throws Exception {
        Path dir = Files.createTempDirectory("models");
        Path f = dir.resolve("t.json");
        Files.writeString(f, LOGISTIC);
        String sha = ModelLoader.sha256(LOGISTIC.getBytes(StandardCharsets.UTF_8));
        Check.isTrue(ModelLoader.load(f, sha).name().equals("t"), "correct hash loads");
        Check.throwsType(SecurityException.class, () -> {
            try {
                ModelLoader.load(f, "0".repeat(64));
            } catch (java.io.IOException e) {
                throw new RuntimeException(e);
            }
        }, "wrong hash");
        Files.writeString(dir.resolve("registry.json"),
                "{\"models\":[{\"name\":\"t\",\"version\":\"1.0.0\",\"file\":\"t.json\",\"sha256\":\"" + sha + "\"}]}");
        Check.isTrue(ModelLoader.fromRegistry(dir.resolve("registry.json"), "t").sha256().equals(sha), "registry");
        Files.writeString(f, LOGISTIC.replace("0.8", "0.9"));                  // tampered after registration
        Check.throwsType(SecurityException.class, () -> {
            try {
                ModelLoader.fromRegistry(dir.resolve("registry.json"), "t");
            } catch (java.io.IOException e) {
                throw new RuntimeException(e);
            }
        }, "tampered file");
    }

    @Test(req = {"AI-01"})
    public void jsonReaderRejectsMalformedInput() {
        Object o = Json.parse("{\"a\":[1,2.5e-3,-4],\"s\":\"x\\\"y\\u0041\",\"t\":true,\"n\":null}");
        Check.close(2.5e-3, Json.doubles(o, "a")[1], 0, "number");
        Check.isTrue("x\"yA".equals(Json.str(o, "s")), "escapes");
        Check.isTrue(Json.parse(Json.write(o)).equals(o), "write/parse round trip");
        for (String bad : new String[] {"{\"a\":1,}", "[1 2]", "{\"a\":1,\"a\":2}", "{\"a\"1}", "\"open", "tru", "{} x"}) {
            Check.throwsType(IllegalArgumentException.class, () -> Json.parse(bad), "malformed: " + bad);
        }
        Check.throwsType(IllegalArgumentException.class, () -> Json.num(o, "s"), "type mismatch");
    }

    @Test(req = {"FHIR-01"})
    public void fhirObservationCarriesCodesAndRefusesInvalidValues() {
        Instant t = Instant.parse("2026-12-01T10:15:30Z");
        Object rr = Json.parse(VitalSignObservation.toJson(VitalSignObservation.Kind.RESPIRATORY_RATE, 14.26, t,
                "Patient/p1", "Device/d1"));
        Check.isTrue("Observation".equals(Json.str(rr, "resourceType")), "resource type");
        Map<String, Object> code = Json.obj(rr, "code");
        Check.isTrue("9279-1".equals(Json.str(Json.list(code, "coding").get(0), "code")), "LOINC respiratory rate");
        Check.close(14.3, Json.num(Json.obj(rr, "valueQuantity"), "value"), 1e-12, "value rounded to 0.1");
        Check.isTrue("/min".equals(Json.str(Json.obj(rr, "valueQuantity"), "code")), "UCUM unit");
        Check.isTrue("2026-12-01T10:15:30Z".equals(Json.str(rr, "effectiveDateTime")), "time");
        Object bad = Json.parse(VitalSignObservation.toJson(VitalSignObservation.Kind.HEART_RATE, Double.NaN, t,
                "Patient/p1", "Device/d1"));
        @SuppressWarnings("unchecked")
        Map<String, Object> m = (Map<String, Object>) bad;
        Check.isTrue(!m.containsKey("valueQuantity"), "no value when quality gate rejects");
        Check.isTrue(m.containsKey("dataAbsentReason"), "dataAbsentReason present");
    }
}

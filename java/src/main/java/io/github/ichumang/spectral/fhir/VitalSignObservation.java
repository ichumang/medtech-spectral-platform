package io.github.ichumang.spectral.fhir;

import io.github.ichumang.spectral.io.Json;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
 
/**
 * HL7 FHIR R4 Observation for a rate-type vital sign (vital-signs profile,
 * LOINC code, UCUM unit "/min"). A value the quality gate rejected is sent
 * without a value and with dataAbsentReason "error", never as a number.
 */
public final class VitalSignObservation {

    public enum Kind {
        RESPIRATORY_RATE("9279-1", "Respiratory rate", "resprate", "breaths/minute"),
        HEART_RATE("8867-4", "Heart rate", "heartrate", "beats/minute");

        final String loinc;
        final String display;
        final String profile;
        final String unit;

        Kind(String loinc, String display, String profile, String unit) {
            this.loinc = loinc;
            this.display = display;
            this.profile = profile;
            this.unit = unit;
        }
    }

    private VitalSignObservation() {
    }

    /** {@code value} NaN means "not available" (quality gate). */
    public static String toJson(Kind kind, double value, Instant time, String patientRef, String deviceRef) {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("resourceType", "Observation");
        o.put("meta", Map.of("profile", List.of("http://hl7.org/fhir/StructureDefinition/" + kind.profile)));
        o.put("status", "final");
        o.put("category", List.of(Map.of("coding", List.of(coding(
                "http://terminology.hl7.org/CodeSystem/observation-category", "vital-signs", "Vital Signs")))));
        Map<String, Object> code = new LinkedHashMap<>();
        code.put("coding", List.of(coding("http://loinc.org", kind.loinc, kind.display)));
        code.put("text", kind.display);
        o.put("code", code);
        o.put("subject", Map.of("reference", patientRef));
        o.put("effectiveDateTime", time.toString());
        if (Double.isFinite(value)) {
            Map<String, Object> q = new LinkedHashMap<>();
            q.put("value", Math.round(value * 10.0) / 10.0);
            q.put("unit", kind.unit);
            q.put("system", "http://unitsofmeasure.org");
            q.put("code", "/min");
            o.put("valueQuantity", q);
        } else {
            Map<String, Object> dar = new LinkedHashMap<>();
            dar.put("coding", List.of(coding("http://terminology.hl7.org/CodeSystem/data-absent-reason", "error", "Error")));
            dar.put("text", "signal quality too low for a reliable value");
            o.put("dataAbsentReason", dar);
        }
        o.put("device", Map.of("reference", deviceRef));
        return Json.write(o);
    }

    private static Map<String, Object> coding(String system, String code, String display) {
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("system", system);
        c.put("code", code);
        c.put("display", display);
        return c;
    }
}

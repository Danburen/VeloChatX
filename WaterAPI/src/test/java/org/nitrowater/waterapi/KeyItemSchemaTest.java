package org.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.domain.config.schema.ItemSchema;
import org.nitrowater.waterapi.domain.config.schema.KeyItemSchema;
import org.nitrowater.waterapi.domain.config.schema.SchemaContext;
import org.nitrowater.waterapi.domain.config.schema.SchemaViolation;
import org.nitrowater.waterapi.domain.config.schema.SchemaViolationType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the required/optional key-tree item schema.
 */
class KeyItemSchemaTest {

    private static List<SchemaViolation> validate(ItemSchema schema, Map<String, Object> item) {
        List<SchemaViolation> violations = new ArrayList<>();
        schema.validate(new SchemaContext("config", "channels.channel-list", "lobby", item), violations);
        return violations;
    }

    @Test
    void missingRequiredKeyIsReported() {
        ItemSchema schema = KeyItemSchema.builder().required("servers").build();

        List<SchemaViolation> violations = validate(schema, Map.of("display", "x"));

        assertEquals(1, violations.size());
        assertEquals(SchemaViolationType.MISSING_KEY, violations.get(0).type());
        assertEquals("servers", violations.get(0).keyPath());
        assertEquals("lobby", violations.get(0).itemName());
    }

    @Test
    void optionalKeyMayBeAbsent() {
        ItemSchema schema = KeyItemSchema.builder()
                .required("servers")
                .optional("welcome", welcome -> welcome.required("enable"))
                .build();

        assertTrue(validate(schema, Map.of("servers", List.of("lobby"))).isEmpty());
    }

    @Test
    void presentOptionalBranchValidatesItsRequiredChildren() {
        ItemSchema schema = KeyItemSchema.builder()
                .required("servers")
                .optional("welcome", welcome -> welcome
                        .required("enable")
                        .required("message"))
                .build();

        List<SchemaViolation> violations = validate(schema,
                Map.of("servers", List.of(), "welcome", Map.of()));

        Set<String> keys = violations.stream().map(SchemaViolation::keyPath).collect(Collectors.toSet());
        assertEquals(Set.of("welcome.enable", "welcome.message"), keys);
    }

    @Test
    void leafValueIsOpaque() {
        ItemSchema schema = KeyItemSchema.builder().required("servers").build();

        // A leaf's value type is never checked (lists included).
        assertTrue(validate(schema, Map.of("servers", "not-a-list")).isEmpty());
    }

    @Test
    void branchWithScalarValueIsWrongType() {
        ItemSchema schema = KeyItemSchema.builder()
                .optional("welcome", welcome -> welcome.required("enable"))
                .build();

        List<SchemaViolation> violations = validate(schema, Map.of("welcome", "yes"));

        assertEquals(1, violations.size());
        assertEquals(SchemaViolationType.WRONG_TYPE, violations.get(0).type());
        assertEquals("welcome", violations.get(0).keyPath());
    }

    @Test
    void listBranchIsOpaque() {
        ItemSchema schema = KeyItemSchema.builder()
                .required("welcome", welcome -> welcome.required("enable"))
                .build();

        assertTrue(validate(schema, Map.of("welcome", List.of("a"))).isEmpty());
    }

    @Test
    void freeformNeverReports() {
        assertTrue(validate(ItemSchema.freeform(), Map.of("anything", 1)).isEmpty());
    }

    @Test
    void duplicateDeclarationFailsFast() {
        assertThrows(IllegalStateException.class,
                () -> KeyItemSchema.builder().required("a").optional("a").build());
    }

    @Test
    void defaultsExposeLeafFallbacksIncludingNested() {
        KeyItemSchema schema = KeyItemSchema.builder()
                .required("servers", List.of())
                .optional("display", "unknown")
                .optional("welcome", welcome -> welcome
                        .required("enable", false)
                        .required("message", ""))
                .build();

        Map<String, Object> defaults = schema.defaults();

        assertEquals(List.of(), defaults.get("servers"));
        assertEquals("unknown", defaults.get("display"));
        assertEquals(false, defaults.get("welcome.enable"));
        assertEquals("", defaults.get("welcome.message"));
        assertEquals(4, defaults.size());
    }

    @Test
    void keysWithoutDefaultAreExcludedFromDefaults() {
        KeyItemSchema schema = KeyItemSchema.builder().required("servers").build();

        assertTrue(schema.defaults().isEmpty());
    }

    @Test
    void freeformSchemaHasNoDefaults() {
        assertTrue(ItemSchema.freeform().defaults().isEmpty());
    }
}

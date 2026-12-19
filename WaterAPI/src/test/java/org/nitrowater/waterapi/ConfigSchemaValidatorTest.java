package org.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.domain.config.schema.ConfigSchemaValidator;
import org.nitrowater.waterapi.domain.config.schema.ItemSchema;
import org.nitrowater.waterapi.domain.config.schema.KeyItemSchema;
import org.nitrowater.waterapi.domain.config.schema.SchemaViolation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for applying item schemas to parsed config data.
 */
class ConfigSchemaValidatorTest {

    @Test
    void validatesMapItemsAndSkipsValidOnes() {
        Map<String, ItemSchema> schemas = Map.of("channels.channel-list",
                KeyItemSchema.builder().required("servers").build());

        Map<String, Object> channels = new LinkedHashMap<>();
        channels.put("login", Map.of("display", "x"));            // missing servers
        channels.put("games", Map.of("servers", List.of("s1")));  // ok
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("channels", Map.of("channel-list", channels));

        List<SchemaViolation> violations = ConfigSchemaValidator.validate(
                schemas, Map.of("config", root));

        assertEquals(1, violations.size());
        SchemaViolation violation = violations.get(0);
        assertEquals("config", violation.configName());
        assertEquals("channels.channel-list", violation.collectionPath());
        assertEquals("login", violation.itemName());
        assertEquals("servers", violation.keyPath());
    }

    @Test
    void absentCollectionProducesNothing() {
        Map<String, ItemSchema> schemas = Map.of("channels.channel-list",
                KeyItemSchema.builder().required("servers").build());

        assertTrue(ConfigSchemaValidator.validate(schemas, Map.of("config", Map.of())).isEmpty());
    }

    @Test
    void listCollectionProducesNothing() {
        Map<String, ItemSchema> schemas = Map.of("server-display.display",
                KeyItemSchema.builder().required("x").build());
        Map<String, Object> root = Map.of("server-display", Map.of("display", List.of("a", "b")));

        assertTrue(ConfigSchemaValidator.validate(schemas, Map.of("config", root)).isEmpty());
    }

    @Test
    void scalarItemsProduceNothing() {
        Map<String, ItemSchema> schemas = Map.of("server-display.display",
                KeyItemSchema.builder().required("x").build());
        Map<String, Object> root = Map.of("server-display", Map.of("display", Map.of("lobby", "[Lobby]")));

        assertTrue(ConfigSchemaValidator.validate(schemas, Map.of("config", root)).isEmpty());
    }
}

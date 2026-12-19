package org.nitrowater.waterapi.domain.config.schema;

import org.nitrowater.waterapi.utils.DataMapperUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Read-only validator that applies {@link ItemSchema}s to the user-owned dynamic collections of
 * parsed config data.
 * <p>
 * Only collections whose value is a mapping are validated; a collection that is absent or is a
 * list is skipped (its items are opaque). Items that are not themselves mappings (scalars/lists)
 * are skipped as well. Producing violations never modifies any config.
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 */
public final class ConfigSchemaValidator {

    private ConfigSchemaValidator() {
    }

    /**
     * Validate every registered collection found in the given config data.
     *
     * @param schemas collection path -&gt; item schema (may be {@code null}/empty)
     * @param configs config file base name -&gt; parsed root data
     * @return violations, ordered by collection path then declaration/item order; never {@code null}
     */
    public static List<SchemaViolation> validate(Map<String, ItemSchema> schemas,
                                                 Map<String, Map<String, Object>> configs) {
        List<SchemaViolation> violations = new ArrayList<>();
        if (schemas == null || schemas.isEmpty() || configs == null || configs.isEmpty()) {
            return violations;
        }
        // Sort collections for a deterministic report order.
        for (Map.Entry<String, ItemSchema> schemaEntry : new TreeMap<>(schemas).entrySet()) {
            String collectionPath = schemaEntry.getKey();
            ItemSchema schema = schemaEntry.getValue();
            if (schema == null) {
                continue;
            }
            for (Map.Entry<String, Map<String, Object>> config : configs.entrySet()) {
                Object collection = DataMapperUtil.getHashMapData(
                        collectionPath.split("\\."), config.getValue());
                if (!(collection instanceof Map<?, ?> collectionMap)) {
                    // Absent, or a list collection (opaque) - nothing to validate.
                    continue;
                }
                for (Map.Entry<?, ?> item : collectionMap.entrySet()) {
                    if (!(item.getValue() instanceof Map<?, ?> itemMap)) {
                        // Scalar/list item: opaque.
                        continue;
                    }
                    @SuppressWarnings("unchecked")
                    Map<String, Object> itemData = (Map<String, Object>) itemMap;
                    schema.validate(new SchemaContext(
                            config.getKey(), collectionPath, String.valueOf(item.getKey()), itemData), violations);
                }
            }
        }
        return violations;
    }
}

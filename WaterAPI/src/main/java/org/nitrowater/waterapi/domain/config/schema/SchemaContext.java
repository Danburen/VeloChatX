package org.nitrowater.waterapi.domain.config.schema;

import java.util.Map;

/**
 * Immutable input handed to an {@link ItemSchema} when validating one item.
 *
 * @param configName     config file base name that holds the collection
 * @param collectionPath dotted path of the collection, e.g. {@code channels.channel-list}
 * @param itemName       the item's key (map) or index (list)
 * @param item           the item's parsed value (always a mapping)
 * @since 2.1.0
 * @author Danburen
 */
public record SchemaContext(String configName,
                            String collectionPath,
                            String itemName,
                            Map<String, Object> item) {
}

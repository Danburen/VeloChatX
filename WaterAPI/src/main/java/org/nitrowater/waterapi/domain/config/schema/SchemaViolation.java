package org.nitrowater.waterapi.domain.config.schema;

/**
 * A single schema violation found in an item of a user-owned dynamic config collection.
 * <p>Read-only: producing a violation never modifies the config.</p>
 *
 * @param configName     config file base name that holds the collection, e.g. {@code config}
 * @param collectionPath dotted path of the collection, e.g. {@code channels.channel-list}
 * @param itemName       the item's key (map) or index (list), e.g. {@code lobby}
 * @param keyPath        dotted path of the offending key inside the item, e.g. {@code welcome.enable}
 * @param type           the violation kind
 * @since 2.1.0
 * @author Danburen
 */
public record SchemaViolation(String configName,
                              String collectionPath,
                              String itemName,
                              String keyPath,
                              SchemaViolationType type) {

    @Override
    public String toString() {
        return configName + ": " + collectionPath + "." + itemName + " -> " + keyPath + " (" + type + ")";
    }
}

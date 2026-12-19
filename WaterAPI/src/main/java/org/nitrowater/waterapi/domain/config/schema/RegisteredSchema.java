package org.nitrowater.waterapi.domain.config.schema;

import org.nitrowater.waterapi.domain.config.application.ConfigManager;
import org.nitrowater.waterapi.domain.shared.config.ConfigKey;

import java.util.Objects;

/**
 * Pairs a user-owned config collection with the {@link ItemSchema} of its items.
 * <p>
 * Keeping the collection key and the schema in one value means they cannot drift apart at
 * registration time, and lets several schemas be registered in a single call
 * ({@link ConfigManager#registerSchemas}). The schema itself stays a pure, location-agnostic
 * validator.
 * </p>
 *
 * @param key    the config key locating the collection
 * @param schema the item schema applied to every item of that collection
 * @since 2.1.0
 * @author Danburen
 */
public record RegisteredSchema(ConfigKey key, ItemSchema schema) {

    public RegisteredSchema {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(schema, "schema");
    }

    /**
     * A collection whitelisted from config diffs / self-update without item-level checks.
     *
     * @param key the config key locating the collection
     * @return a free-form registration
     */
    public static RegisteredSchema freeform(ConfigKey key) {
        return new RegisteredSchema(key, ItemSchema.freeform());
    }
}

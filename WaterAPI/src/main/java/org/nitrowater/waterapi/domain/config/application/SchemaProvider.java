package org.nitrowater.waterapi.domain.config.application;

import org.nitrowater.waterapi.domain.config.schema.RegisteredSchema;

import java.util.List;

/**
 * Implemented by components that own user-owned config collections, so the composition root can
 * register their item schemas in one place instead of hardcoding them.
 * <p>
 * The component owns its collection: the schema and the key it applies to live next to the code
 * that consumes the collection, so they cannot drift apart.
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 * @see RegisteredSchema
 */
public interface SchemaProvider {

    /**
     * @return the schemas of the config collections this component owns; never {@code null}
     */
    List<RegisteredSchema> schemas();
}

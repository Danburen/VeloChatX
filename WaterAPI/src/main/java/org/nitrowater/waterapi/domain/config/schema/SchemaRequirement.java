package org.nitrowater.waterapi.domain.config.schema;

/**
 * Role of a key declared inside an {@link ItemSchema} node.
 *
 * @since 2.1.0
 * @author Danburen
 */
public enum SchemaRequirement {
    /** The key must exist in the item. */
    REQUIRED,
    /**
     * The key may be absent. When it is present, its declared children are still validated
     * (e.g. an optional {@code welcome} block whose {@code enable}/{@code message} are required).
     */
    OPTIONAL
}

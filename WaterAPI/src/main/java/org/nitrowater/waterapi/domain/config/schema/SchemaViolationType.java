package org.nitrowater.waterapi.domain.config.schema;

/**
 * Kind of a {@link SchemaViolation}.
 *
 * @since 2.1.0
 * @author Danburen
 */
public enum SchemaViolationType {
    /** A required key is absent from the item. */
    MISSING_KEY,
    /** A declared branch key exists but is not a mapping (block). */
    WRONG_TYPE
}

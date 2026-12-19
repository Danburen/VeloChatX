package org.nitrowater.waterapi.domain.config.schema;

import java.util.List;
import java.util.Map;

/**
 * Validates a single element ("item") of a user-owned dynamic config collection.
 * <p>
 * Implementations must be <b>read-only</b>: they only append {@link SchemaViolation}s, never
 * modify the config. The default {@link KeyItemSchema} covers required/optional key trees;
 * plugins may provide custom implementations for stricter validation.
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 * @see KeyItemSchema
 * @see ConfigSchemaValidator
 */
@FunctionalInterface
public interface ItemSchema {

    /**
     * Validate one item, appending any violations.
     *
     * @param context    the item being validated
     * @param violations mutable list to append violations to
     */
    void validate(SchemaContext context, List<SchemaViolation> violations);

    /**
     * The declared fallback values of this schema, keyed by dotted key path relative to the item
     * (e.g. {@code welcome.enable} -&gt; {@code false}). Used by plugins as the runtime fallback
     * for user-owned dynamic collections, so the schema is the single source of truth for both
     * validation and defaults.
     *
     * @return dotted key path -&gt; default value; empty when the schema declares none
     */
    default Map<String, Object> defaults() {
        return Map.of();
    }

    /**
     * A schema that performs no validation: the collection is only skipped during config diffs,
     * its items are free-form (single-level optional).
     *
     * @return a no-op {@link ItemSchema}
     */
    static ItemSchema freeform() {
        return (context, violations) -> { };
    }
}

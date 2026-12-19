package org.nitrowater.waterapi.domain.config.schema;

import java.util.List;
import java.util.Map;

/**
 * Typed, null-safe view over {@link ItemSchema#defaults()} of a user-owned dynamic
 * config collection.
 * <p>
 * Keeps the schema the single source of truth for both validation and runtime fallbacks while
 * removing the unchecked casts from the service loaders: a missing key falls back, and a
 * wrongly-typed user value degrades to the fallback instead of throwing.
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 */
public final class SchemaDefaults {

    private final Map<String, Object> defaults;

    /**
     * @param defaults the schema defaults, or {@code null} to use no defaults
     */
    public SchemaDefaults(Map<String, Object> defaults) {
        this.defaults = defaults == null ? Map.of() : defaults;
    }

    /**
     * @return the boolean default for {@code key}, or {@code fallback} when absent/not a boolean
     */
    public boolean bool(String key, boolean fallback) {
        Object value = defaults.get(key);
        return value instanceof Boolean b ? b : fallback;
    }

    /**
     * @return the string default for {@code key}, or {@code fallback} when absent/not a string
     */
    public String string(String key, String fallback) {
        Object value = defaults.get(key);
        return value instanceof String s ? s : fallback;
    }

    /**
     * @return the list default for {@code key}, or {@code fallback} when absent/not a list
     */
    @SuppressWarnings("unchecked")
    public <T> List<T> list(String key, List<T> fallback) {
        Object value = defaults.get(key);
        return value instanceof List<?> list ? (List<T>) list : fallback;
    }
}

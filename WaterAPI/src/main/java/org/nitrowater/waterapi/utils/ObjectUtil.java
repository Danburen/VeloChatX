package org.nitrowater.waterapi.utils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Object-graph helpers: nested {@code Map}/{@code List} navigation (create-or-get and
 * read-only) plus simple null predicates, including batch checks.
 *
 * <p>Complements {@link DataMapperUtil} (value conversion) — this class only walks and
 * shapes structures; it never converts scalar types.</p>
 *
 * <p>Structure helpers are order-preserving ({@link LinkedHashMap}/{@link ArrayList}) and
 * only create nodes when asked, so an already-migrated config is left untouched.</p>
 *
 * @since 2.1.0
 * @author Danburen
 * @see DataMapperUtil
 */
public final class ObjectUtil {

    private ObjectUtil() {
    }

    // ---------------------------------------------------------------------
    // Null predicates
    // ---------------------------------------------------------------------

    /**
     * @param value any reference
     * @return {@code true} when {@code value} is {@code null}
     */
    public static boolean isNull(Object value) {
        return value == null;
    }

    /**
     * @param value any reference
     * @return {@code true} when {@code value} is not {@code null}
     */
    public static boolean nonNull(Object value) {
        return value != null;
    }

    /**
     * Batch check: at least one argument is {@code null}.
     *
     * @param values values to test (a {@code null} array counts as one null element)
     * @return {@code true} when any element is {@code null}
     */
    public static boolean anyNull(Object... values) {
        if (values == null) {
            return true;
        }
        for (Object value : values) {
            if (value == null) {
                return true;
            }
        }
        return false;
    }

    /**
     * Batch check: every argument is {@code null}. An empty array is <b>not</b> all-null
     * (there is nothing to test).
     *
     * @param values values to test
     * @return {@code true} when the array is non-empty and every element is {@code null}
     */
    public static boolean allNull(Object... values) {
        if (values == null || values.length == 0) {
            return false;
        }
        for (Object value : values) {
            if (value != null) {
                return false;
            }
        }
        return true;
    }

    /**
     * First non-null argument, or {@code null} when none (or the array itself is null/empty).
     *
     * @param values candidates in priority order
     * @param <T>    element type
     * @return the first non-null value
     */
    @SafeVarargs
    public static <T> T firstNonNull(T... values) {
        if (values == null) {
            return null;
        }
        for (T value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------------
    // Safe casts
    // ---------------------------------------------------------------------

    /**
     * Cast a YAML/config value to a mutable {@code Map<String, Object>}.
     *
     * @param value any parsed value
     * @return the same instance when it is a map, otherwise {@code null}
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> asMap(Object value) {
        return value instanceof Map<?, ?> ? (Map<String, Object>) value : null;
    }

    /**
     * Cast a YAML/config value to a mutable {@code List<Object>}.
     *
     * @param value any parsed value
     * @return the same instance when it is a list, otherwise {@code null}
     */
    @SuppressWarnings("unchecked")
    public static List<Object> asList(Object value) {
        return value instanceof List<?> ? (List<Object>) value : null;
    }

    // ---------------------------------------------------------------------
    // Structure navigation (create-or-get)
    // ---------------------------------------------------------------------

    /**
     * Get the nested map under {@code key}, creating an empty {@link LinkedHashMap} when the
     * key is absent or holds a non-map value.
     *
     * @param parent non-null parent map
     * @param key    child key
     * @return the existing or newly created child map
     */
    public static Map<String, Object> ensureMap(Map<String, Object> parent, String key) {
        Map<String, Object> existing = asMap(parent.get(key));
        if (existing != null) {
            return existing;
        }
        Map<String, Object> created = new LinkedHashMap<>();
        parent.put(key, created);
        return created;
    }

    /**
     * Get the nested list under {@code key}, creating an empty {@link ArrayList} when the key
     * is absent or holds a non-list value.
     *
     * @param parent non-null parent map
     * @param key    child key
     * @return the existing or newly created child list
     */
    public static List<Object> ensureList(Map<String, Object> parent, String key) {
        List<Object> existing = asList(parent.get(key));
        if (existing != null) {
            return existing;
        }
        List<Object> created = new ArrayList<>();
        parent.put(key, created);
        return created;
    }

    /**
     * Create (or reuse) a nested map along {@code path}, e.g.
     * {@code ensurePath(data, "server", "list")} → {@code server.list}.
     *
     * @param data non-null root map
     * @param path ordered child keys (empty path returns {@code data})
     * @return the map at the end of the path
     */
    public static Map<String, Object> ensurePath(Map<String, Object> data, String... path) {
        Map<String, Object> current = data;
        for (String key : path) {
            current = ensureMap(current, key);
        }
        return current;
    }

    /**
     * Read-only walk along {@code path}. Does not create anything.
     *
     * @param data root map (may be {@code null})
     * @param path  ordered child keys
     * @return the map at the path, or {@code null} when any segment is missing / not a map
     */
    public static Map<String, Object> mapAt(Map<String, Object> data, String... path) {
        Map<String, Object> current = data;
        for (String key : path) {
            if (current == null) {
                return null;
            }
            current = asMap(current.get(key));
        }
        return current;
    }
}

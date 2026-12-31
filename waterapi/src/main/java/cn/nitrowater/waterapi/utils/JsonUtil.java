package cn.nitrowater.waterapi.utils;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Small Gson-backed JSON helper for plugins that do not want to depend on a specific JSON library
 * directly.
 * <p>
 * Serialization keeps HTML characters unescaped and writes {@code null} values explicitly so field
 * presence on the wire matches the caller's DTO. Parsing and field accessors are intentionally
 * lenient: missing fields, {@code null} values and non-primitive values fall back to the supplied
 * default instead of throwing.
 * </p>
 *
 * @since 2.3.0
 */
public final class JsonUtil {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().serializeNulls().create();

    private JsonUtil() {
    }

    /**
     * Serializes a value to JSON.
     *
     * @param value value to serialize, may be {@code null}
     * @return JSON text, including explicit {@code null} object properties
     * @since 2.3.0
     */
    public static String write(Object value) {
        return GSON.toJson(value);
    }

    /**
     * Converts a value to its JSON tree representation.
     *
     * @param value value to convert, may be {@code null}
     * @return JSON element representing the value
     * @since 2.3.0
     */
    public static JsonElement toElement(Object value) {
        return GSON.toJsonTree(value);
    }

    /**
     * Creates an empty JSON object.
     *
     * @return new empty {@link JsonObject}
     * @since 2.3.0
     */
    public static JsonObject object() {
        return new JsonObject();
    }

    /**
     * Parses JSON text of any value type.
     *
     * @param json JSON text
     * @return parsed JSON element
     * @throws com.google.gson.JsonParseException if the text is not valid JSON
     * @since 2.3.0
     */
    public static JsonElement parse(String json) {
        return JsonParser.parseString(json);
    }

    /**
     * Parses JSON text that must be a JSON object.
     *
     * @param json JSON text
     * @return parsed JSON object
     * @throws IllegalArgumentException if the text is not a JSON object
     * @since 2.3.0
     */
    public static JsonObject parseObject(String json) {
        JsonElement parsed = parse(json);
        if (!parsed.isJsonObject()) {
            throw new IllegalArgumentException("Expected a JSON object");
        }
        return parsed.getAsJsonObject();
    }

    /**
     * Leniently parses JSON text that should be a JSON object.
     * <p>
     * Returns {@code null} for {@code null} or blank input, malformed JSON, or valid JSON that is
     * not an object. Use {@link #parseObject(String)} when invalid input must fail fast.
     * </p>
     *
     * @param json JSON text, may be {@code null}
     * @return parsed JSON object, or {@code null}
     * @since 2.3.0
     */
    public static JsonObject parseObjectOrNull(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            JsonElement parsed = parse(json);
            return parsed.isJsonObject() ? parsed.getAsJsonObject() : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    /**
     * Returns a property from the object, or {@code null} when the object is {@code null} or the
     * property is absent.
     */
    private static JsonElement property(JsonObject object, String name) {
        return object == null ? null : object.get(name);
    }

    /**
     * Reads a string property, falling back when the object, property or value is missing or
     * {@code null}.
     *
     * @param object source object, may be {@code null}
     * @param name property name
     * @param fallback value returned when no non-null value is present
     * @return property value or fallback
     * @since 2.3.0
     */
    public static String string(JsonObject object, String name, String fallback) {
        JsonElement value = property(object, name);
        return value == null || value.isJsonNull() ? fallback : value.getAsString();
    }

    /**
     * Reads a numeric property, falling back when the object, property or value is missing, not a
     * primitive, or not a valid long.
     *
     * @param object source object, may be {@code null}
     * @param name property name
     * @param fallback value returned when the property cannot be read as a long
     * @return property value or fallback
     * @since 2.3.0
     */
    public static long number(JsonObject object, String name, long fallback) {
        JsonElement value = property(object, name);
        if (value == null || !value.isJsonPrimitive()) {
            return fallback;
        }
        try {
            return value.getAsLong();
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    /**
     * Reads a boolean property, falling back when the object, property or value is missing or not a
     * primitive.
     *
     * @param object source object, may be {@code null}
     * @param name property name
     * @param fallback value returned when the property is absent or not a primitive
     * @return property value or fallback
     * @since 2.3.0
     */
    public static boolean bool(JsonObject object, String name, boolean fallback) {
        JsonElement value = property(object, name);
        return value == null || !value.isJsonPrimitive() ? fallback : value.getAsBoolean();
    }
}

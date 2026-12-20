package cn.nitrowater.velochatx.domain.remote;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** Small JSON adapter so no plugin code needs to know which JSON library is bundled. */
public final class RemoteJson {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private RemoteJson() {
    }

    public static String write(Object value) {
        return GSON.toJson(value);
    }

    public static JsonObject object() {
        return new JsonObject();
    }

    public static JsonObject parseObject(String json) {
        JsonElement parsed = JsonParser.parseString(json);
        if (!parsed.isJsonObject()) {
            throw new IllegalArgumentException("Expected a JSON object");
        }
        return parsed.getAsJsonObject();
    }

    private static JsonElement property(JsonObject object, String name) {
        return object == null ? null : object.get(name);
    }

    public static String string(JsonObject object, String name, String fallback) {
        JsonElement value = property(object, name);
        return value == null || value.isJsonNull() ? fallback : value.getAsString();
    }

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

    public static boolean bool(JsonObject object, String name, boolean fallback) {
        JsonElement value = property(object, name);
        return value == null || !value.isJsonPrimitive() ? fallback : value.getAsBoolean();
    }
}

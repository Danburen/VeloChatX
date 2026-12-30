package cn.nitrowater.waterapi;

import cn.nitrowater.waterapi.utils.JsonUtil;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonUtilTest {

    @Test
    void writeKeepsNullsAndHtmlUnescaped() {
        JsonObject object = JsonUtil.object();
        object.addProperty("name", "<a>");
        object.addProperty("message", (String) null);

        assertEquals("{\"name\":\"<a>\",\"message\":null}", JsonUtil.write(object));
    }

    @Test
    void parseObjectRejectsNonObjects() {
        assertEquals("v", JsonUtil.parseObject("{\"k\":\"v\"}").get("k").getAsString());
        assertThrows(IllegalArgumentException.class, () -> JsonUtil.parseObject("[1,2]"));
    }

    @Test
    void fieldAccessorsFallBackForMissingNullAndWrongTypes() {
        JsonObject object = JsonUtil.parseObject(
                "{\"text\":null,\"num\":\"12\",\"bad\":\"x\",\"flag\":false}");

        assertEquals("fallback", JsonUtil.string(object, "missing", "fallback"));
        assertEquals("fallback", JsonUtil.string(object, "text", "fallback"));
        assertEquals(12L, JsonUtil.number(object, "num", 5L));
        assertEquals(5L, JsonUtil.number(object, "bad", 5L));
        assertEquals(5L, JsonUtil.number(null, "num", 5L));
        assertFalse(JsonUtil.bool(object, "flag", true));
        assertTrue(JsonUtil.bool(object, "missing", true));
        assertFalse(JsonUtil.bool(object, "num", true));
    }
}

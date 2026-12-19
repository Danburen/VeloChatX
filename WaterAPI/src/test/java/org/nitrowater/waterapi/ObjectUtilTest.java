package org.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.utils.ObjectUtil;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards {@link ObjectUtil}: null predicates (incl. batch) and nested structure helpers.
 */
class ObjectUtilTest {

    // ------------------------------------------------------------------
    // Null predicates
    // ------------------------------------------------------------------

    @Test
    void isNullAndNonNull() {
        assertTrue(ObjectUtil.isNull(null));
        assertFalse(ObjectUtil.isNull("x"));
        assertTrue(ObjectUtil.nonNull("x"));
        assertFalse(ObjectUtil.nonNull(null));
    }

    @Test
    void anyNullBatch() {
        assertTrue(ObjectUtil.anyNull((Object[]) null));
        assertTrue(ObjectUtil.anyNull("a", null, "c"));
        assertTrue(ObjectUtil.anyNull((Object) null));
        assertFalse(ObjectUtil.anyNull("a", "b"));
        assertFalse(ObjectUtil.anyNull()); // empty: nothing is null
    }

    @Test
    void allNullBatch() {
        assertTrue(ObjectUtil.allNull(null, null));
        assertFalse(ObjectUtil.allNull(null, "x"));
        assertFalse(ObjectUtil.allNull("x", null));
        assertFalse(ObjectUtil.allNull()); // empty is not "all null"
        assertFalse(ObjectUtil.allNull((Object[]) null));
    }

    @Test
    void firstNonNullPicksFirstPresent() {
        assertEquals("b", ObjectUtil.firstNonNull(null, "b", "c"));
        assertEquals("a", ObjectUtil.firstNonNull("a", "b"));
        assertNull(ObjectUtil.firstNonNull(null, (String) null));
        assertNull(ObjectUtil.firstNonNull((String[]) null));
    }

    // ------------------------------------------------------------------
    // Safe casts
    // ------------------------------------------------------------------

    @Test
    void asMapAndAsListReturnNullForWrongTypes() {
        assertNull(ObjectUtil.asMap(List.of()));
        assertNull(ObjectUtil.asList(Map.of()));
        assertNull(ObjectUtil.asMap(null));
        assertNull(ObjectUtil.asList("x"));
    }

    @Test
    void asMapAndAsListPassThroughMatchingTypes() {
        Map<String, Object> map = new LinkedHashMap<>();
        List<Object> list = new ArrayList<>();
        assertSame(map, ObjectUtil.asMap(map));
        assertSame(list, ObjectUtil.asList(list));
    }

    // ------------------------------------------------------------------
    // Structure navigation
    // ------------------------------------------------------------------

    @Test
    void ensureMapReusesExistingAndCreatesWhenMissingOrWrongType() {
        Map<String, Object> data = new LinkedHashMap<>();

        Map<String, Object> created = ObjectUtil.ensureMap(data, "nested");
        assertTrue(created.isEmpty());
        assertSame(created, ObjectUtil.ensureMap(data, "nested"));

        data.put("broken", "not-a-map");
        Map<String, Object> replaced = ObjectUtil.ensureMap(data, "broken");
        assertTrue(replaced.isEmpty());
        assertSame(replaced, data.get("broken"));
    }

    @Test
    void ensureListReusesExistingArrayList() {
        Map<String, Object> data = new LinkedHashMap<>();
        List<Object> created = ObjectUtil.ensureList(data, "items");
        assertTrue(created.isEmpty());
        created.add("x");
        assertSame(created, ObjectUtil.ensureList(data, "items"));

        data.put("broken", Map.of());
        assertTrue(ObjectUtil.ensureList(data, "broken").isEmpty());
    }

    @Test
    void ensurePathCreatesNestedSectionsInOrder() {
        Map<String, Object> data = new LinkedHashMap<>();

        Map<String, Object> end = ObjectUtil.ensurePath(data, "server", "list", "lobby");
        assertTrue(end.isEmpty());
        assertTrue(data.containsKey("server"));
        assertSame(end, ObjectUtil.mapAt(data, "server", "list", "lobby"));
    }

    @Test
    void mapAtIsReadOnlyAndNullSafe() {
        Map<String, Object> data = new LinkedHashMap<>();
        assertNull(ObjectUtil.mapAt(data, "missing"));
        assertNull(ObjectUtil.mapAt(null, "a"));

        data.put("a", Map.of("b", 1));
        assertEquals(Map.of("b", 1), ObjectUtil.mapAt(data, "a"));
        // "b" is a scalar, not a map
        assertNull(ObjectUtil.mapAt(data, "a", "b"));
        // nothing was created by the read-only walk
        assertFalse(data.containsKey("missing"));
    }
}

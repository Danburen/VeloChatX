package cn.nitrowater.waterapi;

import cn.nitrowater.waterapi.hock.MiniPlaceholdersHook;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNull;

class MiniPlaceholdersHookTest {

    @Test
    void returnsNullWithoutLoadingApiWhenPluginMissing() {
        assertNull(MiniPlaceholdersHook.createIfAvailable(id -> false, null));
    }
}

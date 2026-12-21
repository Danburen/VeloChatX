package cn.nitrowater.velochatx.domain.remote;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import cn.nitrowater.velochatx.domain.remote.rpc.RemoteCapability;

class RemoteCapabilityTest {

    @Test
    void capabilityListIsExplicitAndMapsEveryMethodOnce() {
        assertEquals(Set.of("status", "onlinePlayers", "queryAuditLog", "broadcast", "reload"),
                RemoteCapability.methods());
        assertEquals(5, RemoteCapability.values().length);
        for (RemoteCapability capability : RemoteCapability.values()) {
            assertEquals(capability, RemoteCapability.fromMethod(capability.method()).orElseThrow());
        }
        assertTrue(RemoteCapability.fromMethod("execute").isEmpty());
        assertTrue(RemoteCapability.fromMethod(null).isEmpty());
    }

    @Test
    void onlyStateChangingSystemMethodsRequireConfirmation() {
        assertFalse(RemoteCapability.STATUS.requiresConfirmation());
        assertFalse(RemoteCapability.ONLINE_PLAYERS.requiresConfirmation());
        assertFalse(RemoteCapability.QUERY_AUDIT_LOG.requiresConfirmation());
        assertFalse(RemoteCapability.BROADCAST.requiresConfirmation());
        assertTrue(RemoteCapability.RELOAD.requiresConfirmation());
    }
}

package cn.nitrowater.velochatx.domain.remote;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import cn.nitrowater.velochatx.domain.remote.rpc.RemoteCapability;

class RemoteCapabilityTest {

    @Test
    void explicitStatusAndAnnounceCapabilitiesAreExposed() {
        assertEquals(Set.of("status", "announce"), RemoteCapability.methods());
        assertEquals(2, RemoteCapability.values().length);
        assertEquals(RemoteCapability.STATUS, RemoteCapability.fromMethod("status").orElseThrow());
        assertEquals(RemoteCapability.ANNOUNCE, RemoteCapability.fromMethod("announce").orElseThrow());
        for (String method : List.of("onlinePlayers", "broadcast", "reload", "queryAuditLog", "execute")) {
            assertTrue(RemoteCapability.fromMethod(method).isEmpty(), method);
        }
        assertTrue(RemoteCapability.fromMethod(null).isEmpty());
    }
}

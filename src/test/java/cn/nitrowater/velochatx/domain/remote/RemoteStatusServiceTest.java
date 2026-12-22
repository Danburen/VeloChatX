package cn.nitrowater.velochatx.domain.remote;

import cn.nitrowater.velochatx.domain.remote.rpc.RemoteStatusService;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RemoteStatusServiceTest {

    @Test
    void statusPayloadKeepsOnlyOnlineCountVersionsAndState() {
        RemoteStatusService service = new RemoteStatusService(() -> 7, "2.1.0", "Velocity 3.4.0");

        JsonObject data = service.execute("status", RemoteJson.object());

        assertEquals("RUNNING", data.get("state").getAsString());
        assertEquals(7, data.get("onlinePlayers").getAsInt());
        assertEquals("2.1.0", data.get("pluginVersion").getAsString());
        assertEquals("Velocity 3.4.0", data.get("proxyVersion").getAsString());
        assertEquals(4, data.size());
    }

    @Test
    void statusVersionsAreClampedAndCountIsNeverNegative() {
        RemoteStatusService service =
                new RemoteStatusService(() -> -3, "2.1.0", "Velocity " + "Z".repeat(100));

        JsonObject data = service.execute("status", RemoteJson.object());

        assertEquals(0, data.get("onlinePlayers").getAsInt());
        assertTrue(data.get("proxyVersion").getAsString().length() <= 64);
    }

    @Test
    void otherMethodsAreRejected() {
        RemoteStatusService service = new RemoteStatusService(() -> 1, "2.1.0", "3.4.0");

        assertThrows(IllegalArgumentException.class,
                () -> service.execute("broadcast", RemoteJson.object()));
    }
}

package cn.nitrowater.velochatx.domain.remote;

import cn.nitrowater.waterapi.utils.JsonUtil;
import cn.nitrowater.velochatx.domain.broadcast.BroadcastServiceImpl;
import cn.nitrowater.velochatx.domain.channel.ChannelServiceImpl;
import cn.nitrowater.velochatx.domain.remote.rpc.RemoteCapability;
import cn.nitrowater.velochatx.domain.remote.rpc.handler.RemoteAnnounceService;
import cn.nitrowater.velochatx.domain.server.ServerServiceImpl;
import cn.nitrowater.velochatx.testsupport.FakeColoredMessageSender;
import cn.nitrowater.velochatx.testsupport.FakeLoggerService;
import cn.nitrowater.velochatx.testsupport.FakeSchedulerService;
import cn.nitrowater.velochatx.testsupport.FakeWProxyServer;
import cn.nitrowater.velochatx.testsupport.TestConfigs;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholderServiceImpl;
import cn.nitrowater.waterapi.domain.spi.PlayerActionService;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RemoteAnnounceServiceTest {

    private FakeColoredMessageSender sender;
    private RemoteAnnounceService service;

    @BeforeEach
    void setUp() {
        FakeWProxyServer proxy = new FakeWProxyServer();
        proxy.registerServer("lobby");
        proxy.registerServer("server1");
        proxy.registerServer("server2");

        PlaceholderServiceImpl placeholders = new PlaceholderServiceImpl();
        placeholders.register("server", context -> context.getServerName().orElse(""));
        sender = new FakeColoredMessageSender(placeholders);

        var main = TestConfigs.config(
                "channels.global", false,
                "server.list.lobby.channels", List.of("login"),
                "server.list.server1.channels", List.of("login"),
                "server.list.server2.channels", List.of("games"),
                "channels.channel-list.login.display", "[Login]",
                "channels.channel-list.games.display", "[Games]");
        ServerServiceImpl serverService = new ServerServiceImpl(main, proxy);
        serverService.init();
        ChannelServiceImpl channelService = new ChannelServiceImpl(main, serverService);
        channelService.init();
        BroadcastServiceImpl broadcastService = new BroadcastServiceImpl(
                null, null, serverService, channelService, proxy, placeholders,
                new PlayerActionService(sender), new FakeSchedulerService(), new FakeLoggerService());
        broadcastService.updateConfig(TestConfigs.config(
                "global.enable", false,
                "locale.enable", false,
                "announcement.prefix", "[A] "));
        service = new RemoteAnnounceService(broadcastService);
    }

    @Test
    void announceDefaultsToAllWithStructuredParams() {
        assertEquals(List.of(RemoteCapability.ANNOUNCE), service.getSupportedCapabilities());
        JsonObject params = JsonUtil.object();
        params.addProperty("message", "Remote hello");

        JsonObject data = service.execute(RemoteCapability.ANNOUNCE, params);

        assertTrue(data.get("sent").getAsBoolean());
        assertEquals("all", data.get("scope").getAsString());
        assertEquals("", data.get("target").getAsString());
        assertEquals(3, data.get("servers").getAsInt());
        assertEquals(List.of("[A] Remote hello"), sender.allBroadcasts);
    }

    @Test
    void announceSupportsScopedTargetsAndProxyAlias() {
        JsonObject channelParams = JsonUtil.object();
        channelParams.addProperty("message", "Hello {server}");
        channelParams.addProperty("scope", "channel");
        channelParams.addProperty("target", "login");

        JsonObject channelData = service.execute(RemoteCapability.ANNOUNCE, channelParams);

        assertEquals("channel", channelData.get("scope").getAsString());
        assertEquals("login", channelData.get("target").getAsString());
        assertEquals(2, channelData.get("servers").getAsInt());
        assertEquals(List.of("[A] Hello lobby"), sender.serverBroadcastTexts("lobby"));
        assertEquals(List.of("[A] Hello server1"), sender.serverBroadcastTexts("server1"));

        JsonObject proxyParams = JsonUtil.object();
        proxyParams.addProperty("message", "Alias");
        proxyParams.addProperty("scope", "proxy");
        assertEquals("all", service.execute(RemoteCapability.ANNOUNCE, proxyParams).get("scope").getAsString());
        assertEquals(List.of("[A] Alias"), sender.allBroadcasts);
    }

    @Test
    void announceRejectsMalformedParamsAndUnknownTargets() {
        assertThrows(IllegalArgumentException.class,
                () -> service.execute(RemoteCapability.ANNOUNCE, JsonUtil.object()));

        JsonObject blank = JsonUtil.object();
        blank.addProperty("message", " ");
        assertThrows(IllegalArgumentException.class,
                () -> service.execute(RemoteCapability.ANNOUNCE, blank));

        JsonObject noTarget = JsonUtil.object();
        noTarget.addProperty("message", "Hi");
        noTarget.addProperty("scope", "server");
        assertThrows(IllegalArgumentException.class,
                () -> service.execute(RemoteCapability.ANNOUNCE, noTarget));

        JsonObject badScope = JsonUtil.object();
        badScope.addProperty("message", "Hi");
        badScope.addProperty("scope", "world");
        assertThrows(IllegalArgumentException.class,
                () -> service.execute(RemoteCapability.ANNOUNCE, badScope));

        JsonObject nonStringScope = JsonUtil.object();
        nonStringScope.addProperty("message", "Hi");
        nonStringScope.addProperty("scope", 1);
        assertThrows(IllegalArgumentException.class,
                () -> service.execute(RemoteCapability.ANNOUNCE, nonStringScope));

        JsonObject nonStringTarget = JsonUtil.object();
        nonStringTarget.addProperty("message", "Hi");
        nonStringTarget.addProperty("scope", "server");
        nonStringTarget.addProperty("target", 1);
        assertThrows(IllegalArgumentException.class,
                () -> service.execute(RemoteCapability.ANNOUNCE, nonStringTarget));

        JsonObject unknown = JsonUtil.object();
        unknown.addProperty("message", "Hi");
        unknown.addProperty("scope", "server");
        unknown.addProperty("target", "ghost");
        assertThrows(IllegalArgumentException.class,
                () -> service.execute(RemoteCapability.ANNOUNCE, unknown));

        assertTrue(sender.allBroadcasts.isEmpty());
        assertTrue(sender.serverBroadcasts.isEmpty());
        assertThrows(IllegalArgumentException.class,
                () -> service.execute(RemoteCapability.STATUS, JsonUtil.object()));
    }
}

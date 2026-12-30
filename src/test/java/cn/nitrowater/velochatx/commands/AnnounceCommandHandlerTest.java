package cn.nitrowater.velochatx.commands;

import cn.nitrowater.velochatx.domain.broadcast.BroadcastServiceImpl;
import cn.nitrowater.velochatx.domain.channel.ChannelServiceImpl;
import cn.nitrowater.velochatx.domain.server.ServerServiceImpl;
import cn.nitrowater.velochatx.domain.shared.CommandHelper;
import cn.nitrowater.velochatx.testsupport.FakeColoredMessageSender;
import cn.nitrowater.velochatx.testsupport.FakeCommandSource;
import cn.nitrowater.velochatx.testsupport.FakeLoggerService;
import cn.nitrowater.velochatx.testsupport.FakeMessageService;
import cn.nitrowater.velochatx.testsupport.FakeSchedulerService;
import cn.nitrowater.velochatx.testsupport.FakeWProxyServer;
import cn.nitrowater.velochatx.testsupport.TestConfigs;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholderServiceImpl;
import cn.nitrowater.waterapi.domain.spi.PlayerActionService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnnounceCommandHandlerTest {

    private FakeColoredMessageSender sender;
    private AnnounceCommandHandler handler;

    @BeforeEach
    void setUp() {
        FakeWProxyServer proxy = new FakeWProxyServer();
        proxy.registerServer("lobby");
        proxy.registerServer("server1");
        proxy.registerServer("server2");

        PlaceholderServiceImpl placeholders = new PlaceholderServiceImpl();
        placeholders.register("server", context -> context.getServerName().orElse(""));
        sender = new FakeColoredMessageSender(placeholders);

        ServerServiceImpl serverService = new ServerServiceImpl(TestConfigs.config(
                "channels.global", false,
                "server.list.lobby.channels", List.of("login"),
                "server.list.server1.channels", List.of("login"),
                "server.list.server2.channels", List.of("games"),
                "channels.channel-list.login.display", "[Login]",
                "channels.channel-list.games.display", "[Games]"), proxy);
        serverService.init();
        ChannelServiceImpl channelService = new ChannelServiceImpl(TestConfigs.config(
                "channels.global", false,
                "server.list.lobby.channels", List.of("login"),
                "server.list.server1.channels", List.of("login"),
                "server.list.server2.channels", List.of("games"),
                "channels.channel-list.login.display", "[Login]",
                "channels.channel-list.games.display", "[Games]"), serverService);
        channelService.init();
        BroadcastServiceImpl broadcastService = new BroadcastServiceImpl(
                null, null, serverService, channelService, proxy, placeholders,
                new PlayerActionService(sender), new FakeSchedulerService(), new FakeLoggerService());
        broadcastService.updateConfig(TestConfigs.config(
                "global.enable", false,
                "locale.enable", false,
                "announcement.prefix", "[A] "));

        FakeMessageService messages = new FakeMessageService()
                .put("incorrect-command-arguments-message", "Args")
                .put("announce-command-format-message", "Usage announce")
                .put("announce-success-message", "Sent %s to %d server(s)")
                .put("announce-unknown-server-message", "Unknown server %s")
                .put("announce-unknown-channel-message", "Unknown channel %s")
                .put("announce-failure-message", "Failed %s");
        CommandHelper helper = new CommandHelper(messages, placeholders, proxy, Locale.ENGLISH);
        handler = new AnnounceCommandHandler(broadcastService, serverService, channelService, helper);
    }

    @Test
    void defaultScopeSendsTheWholeMessageTailToAllServers() {
        FakeCommandSource console = FakeCommandSource.console();

        assertTrue(handler.execute(console, new String[]{"announce", "Hello", "whole", "world"}));

        assertEquals(List.of("[A] Hello whole world"), sender.allBroadcasts);
        assertEquals(List.of("Sent all to 3 server(s)"), console.messages);
    }

    @Test
    void serverAndChannelSubcommandsUsePositionalTargets() {
        FakeCommandSource console = FakeCommandSource.console();

        assertTrue(handler.execute(console, new String[]{
                "announce", "server", "lobby", "Hello", "{server}"}));
        assertEquals(List.of("[A] Hello lobby"), sender.serverBroadcastTexts("lobby"));

        assertTrue(handler.execute(console, new String[]{
                "announce", "channel", "login", "Channel", "notice"}));
        assertEquals(List.of("[A] Hello lobby", "[A] Channel notice"),
                sender.serverBroadcastTexts("lobby"));
        assertEquals(List.of("[A] Channel notice"), sender.serverBroadcastTexts("server1"));
        assertTrue(sender.serverBroadcastTexts("server2").isEmpty());
    }

    @Test
    void proxyIsAcceptedAsACompatibilityAliasForAll() {
        FakeCommandSource console = FakeCommandSource.console();

        assertTrue(handler.execute(console, new String[]{"announce", "proxy", "Legacy"}));

        assertEquals(List.of("[A] Legacy"), sender.allBroadcasts);
    }

    @Test
    void invalidArgumentsAndUnknownTargetsFailWithoutSending() {
        FakeCommandSource console = FakeCommandSource.console();

        assertFalse(handler.execute(console, new String[]{"announce"}));
        assertFalse(handler.execute(console, new String[]{"announce", "all"}));
        assertFalse(handler.execute(console, new String[]{"announce", "server", "lobby"}));
        assertFalse(handler.execute(console, new String[]{"announce", "server", "ghost", "Hi"}));
        assertFalse(handler.execute(console, new String[]{"announce", "channel", "missing", "Hi"}));

        assertTrue(sender.allBroadcasts.isEmpty());
        assertTrue(sender.serverBroadcasts.isEmpty());
        assertTrue(console.messages.stream().anyMatch(m -> m.contains("Unknown server ghost")));
        assertTrue(console.messages.stream().anyMatch(m -> m.contains("Unknown channel missing")));
        assertTrue(console.messages.contains("Usage announce"));
    }

    @Test
    void tabCompletionSuggestsScopesAndTargets() {
        FakeCommandSource source = FakeCommandSource.console();

        assertEquals(List.of("all", "server", "channel"),
                handler.tabComplete(source, new String[]{"announce", ""}));
        assertEquals(List.of("lobby", "server1", "server2"),
                handler.tabComplete(source, new String[]{"announce", "server", ""}));
        assertEquals(List.of("games", "login"),
                handler.tabComplete(source, new String[]{"announce", "channel", ""}));
        assertTrue(handler.tabComplete(source,
                new String[]{"announce", "all", "message"}).isEmpty());
    }
}

package cn.nitrowater.velochatx.commands;

import cn.nitrowater.velochatx.domain.player.PlayerServiceImpl;
import cn.nitrowater.velochatx.domain.player.infra.PlayerBanMapper;
import cn.nitrowater.velochatx.domain.player.infra.PlayerBlockedMapper;
import cn.nitrowater.velochatx.domain.player.infra.PlayerMapper;
import cn.nitrowater.velochatx.domain.player.infra.PlayerStatusMapper;
import cn.nitrowater.velochatx.domain.shared.CommandHelper;
import cn.nitrowater.velochatx.mapper.migration.V001__CreatePlayerTables;
import cn.nitrowater.velochatx.mapper.migration.V002__CreateIgnoreRejectTables;
import cn.nitrowater.velochatx.mapper.migration.V003__CreateRemoteTables;
import cn.nitrowater.velochatx.testsupport.FakeCommandSource;
import cn.nitrowater.velochatx.testsupport.FakeMessageService;
import cn.nitrowater.velochatx.testsupport.FakePermissionService;
import cn.nitrowater.velochatx.testsupport.FakeWProxyServer;
import cn.nitrowater.velochatx.testsupport.TestPlayers;
import cn.nitrowater.waterapi.domain.infra.io.database.H2DataBase;
import cn.nitrowater.waterapi.domain.infra.io.database.migration.MigrationManager;
import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholderServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.time.Duration;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerCommandHandlerTest {

    private H2DataBase db;
    private PlayerMapper playerMapper;
    private PlayerServiceImpl playerService;
    private FakeWProxyServer proxy;
    private FakeMessageService messages;
    private PlayerCommandHandler handler;

    @BeforeEach
    void setUp() throws Exception {
        File dbFile = File.createTempFile("velochatx-player-command", ".db");
        assertTrue(dbFile.delete());
        db = new H2DataBase(dbFile);
        new MigrationManager(db, List.of(
                new V001__CreatePlayerTables(),
                new V002__CreateIgnoreRejectTables(),
                new V003__CreateRemoteTables()
        )).migrate();
        playerMapper = new PlayerMapper(db);
        proxy = new FakeWProxyServer();
        playerService = new PlayerServiceImpl(
                new FakePermissionService(),
                playerMapper,
                new PlayerStatusMapper(db),
                new PlayerBlockedMapper(db),
                new PlayerBanMapper(db));
        messages = new FakeMessageService()
                .put("me-chat-line", "Chat: %s")
                .put("me-chat-enabled-value", "enabled")
                .put("me-chat-disabled-value", "disabled")
                .put("me-ban-line", "Ban: %s")
                .put("me-ban-none-value", "none")
                .put("me-ban-temporary-value", "%s")
                .put("me-ban-permanent-value", "permanent")
                .put("me-blocked-line", "Blocked: %s")
                .put("me-blocked-none-value", "none")
                .put("me-blocked-list-value", "%s")
                .put("me-command-format-message", "Usage me")
                .put("on-command-format-message", "Usage on")
                .put("incorrect-command-arguments-message", "Args");
        PlaceholderServiceImpl placeholders = new PlaceholderServiceImpl();
        CommandHelper helper = new CommandHelper(messages, placeholders, proxy, Locale.ENGLISH);
        handler = new PlayerCommandHandler(playerService, proxy, placeholders, helper);
    }

    @AfterEach
    void tearDown() {
        if (db != null) {
            db.close();
        }
    }

    @Test
    void meShowsChatBanAndBlockedStatus() {
        playerMapper.insertPlayerRecord(TestPlayers.uuidOf("Alice"), "Alice");
        playerMapper.insertPlayerRecord(TestPlayers.uuidOf("Bob"), "Bob");
        playerMapper.insertPlayerRecord(TestPlayers.uuidOf("Carol"), "Carol");
        UPlayer alice = TestPlayers.online(proxy, "Alice", "lobby");
        UPlayer bob = TestPlayers.online(proxy, "Bob", "lobby");
        UPlayer carol = TestPlayers.online(proxy, "Carol", "lobby");
        FakeCommandSource source = FakeCommandSource.player("Alice", alice.getUuid(), Locale.ENGLISH);

        assertTrue(handler.execute(source, new String[]{"me"}));
        assertEquals(List.of("Chat: enabled", "Ban: none", "Blocked: none"),
                source.messages);

        source.messages.clear();
        playerService.setChatOffline(alice.getUuid(), true);
        playerService.blockPlayer(alice.getUuid(), carol.getUuid());
        playerService.blockPlayer(alice.getUuid(), bob.getUuid());
        playerService.banPlayer(alice.getUuid(), Duration.ofMinutes(10));
        assertTrue(handler.execute(source, new String[]{"me"}));
        assertEquals("Chat: disabled", source.messages.get(0));
        assertTrue(source.messages.get(1).startsWith("Ban: "));
        assertFalse(source.messages.get(1).equals("Ban: none"));
        assertEquals("Blocked: Bob, Carol", source.messages.get(2));

        source.messages.clear();
        playerService.banPlayerPermanently(alice.getUuid());
        assertTrue(handler.execute(source, new String[]{"me"}));
        assertEquals("Ban: permanent", source.messages.get(1));
    }

    @Test
    void onRejectsExtraArguments() {
        UPlayer alice = TestPlayers.online(proxy, "Alice", "lobby");
        FakeCommandSource source = FakeCommandSource.player("Alice", alice.getUuid(), Locale.ENGLISH);

        assertFalse(handler.execute(source, new String[]{"on", "extra"}));
        assertEquals(List.of("§cArgs§r", "Usage on"), source.messages);
    }
}

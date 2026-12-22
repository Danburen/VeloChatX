package cn.nitrowater.velochatx.commands;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import cn.nitrowater.velochatx.domain.player.BanStatus;
import cn.nitrowater.velochatx.domain.player.PlayerServiceImpl;
import cn.nitrowater.velochatx.domain.player.infra.PlayerBanMapper;
import cn.nitrowater.velochatx.domain.player.infra.PlayerBlockedMapper;
import cn.nitrowater.velochatx.domain.player.infra.PlayerMapper;
import cn.nitrowater.velochatx.domain.player.infra.PlayerStatusMapper;
import cn.nitrowater.velochatx.domain.shared.CommandHelper;
import cn.nitrowater.velochatx.mapper.migration.V001__CreatePlayerTables;
import cn.nitrowater.velochatx.mapper.migration.V002__CreateIgnoreRejectTables;
import cn.nitrowater.velochatx.mapper.migration.V003__CreateRemoteTables;
import cn.nitrowater.velochatx.testsupport.FakeColoredMessageSender;
import cn.nitrowater.velochatx.testsupport.FakeCommandSource;
import cn.nitrowater.velochatx.testsupport.FakeMessageService;
import cn.nitrowater.velochatx.testsupport.FakePermissionService;
import cn.nitrowater.velochatx.testsupport.FakeWProxyServer;
import cn.nitrowater.velochatx.testsupport.TestPlayers;
import cn.nitrowater.waterapi.domain.infra.io.database.H2DataBase;
import cn.nitrowater.waterapi.domain.infra.io.database.migration.MigrationManager;
import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholderServiceImpl;
import cn.nitrowater.waterapi.domain.shared.common.WColor;
import cn.nitrowater.waterapi.domain.spi.PlayerActionService;

import java.io.File;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Command-layer tests for {@link BanCommandHandler}: argument validation, offline lookup,
 * permanent/temporary bans, unbans, self protection and tab completion.
 */
class BanCommandHandlerTest {

    private H2DataBase db;
    private PlayerMapper playerMapper;
    private PlayerBanMapper banMapper;
    private PlayerServiceImpl playerService;
    private FakeWProxyServer proxy;
    private FakeMessageService messages;
    private FakeColoredMessageSender sender;
    private BanCommandHandler handler;

    private static H2DataBase freshDatabase() throws Exception {
        File dbFile = File.createTempFile("velochatx-ban-command", ".db");
        assertTrue(dbFile.delete());
        H2DataBase database = new H2DataBase(dbFile);
        new MigrationManager(database, List.of(
                new V001__CreatePlayerTables(),
                new V002__CreateIgnoreRejectTables(),
                new V003__CreateRemoteTables()
        )).migrate();
        return database;
    }

    @BeforeEach
    void setUp() throws Exception {
        db = freshDatabase();
        playerMapper = new PlayerMapper(db);
        banMapper = new PlayerBanMapper(db);
        playerService = new PlayerServiceImpl(
                new FakePermissionService(),
                playerMapper,
                new PlayerStatusMapper(db),
                new PlayerBlockedMapper(db),
                banMapper);
        proxy = new FakeWProxyServer();
        messages = new FakeMessageService()
                .put("ban-success-message", "Banned %s for %s")
                .put("ban-extended-success-message", "Extended %s by %s; remaining %s")
                .put("ban-permanent-success-message", "Banned %s forever")
                .put("ban-invalid-duration-message", "Bad duration %s")
                .put("unban-success-message", "Unbanned %s")
                .put("unban-not-banned-message", "Not banned %s")
                .put("fail-find-player-message", "Missing %s")
                .put("no-self-action-message", "Self")
                .put("incorrect-command-arguments-message", "Args")
                .put("ban-command-format-message", "Usage ban")
                .put("ban-list-command-format-message", "Usage ban list")
                .put("ban-list-title-message", "Bans (%s) | Player | Remaining time (- = permanent)")
                .put("ban-list-entry-message", "%s | %s")
                .put("ban-list-empty-message", "No bans")
                .put("unban-command-format-message", "Usage unban")
                .put("banned-message", "Banned notice %s")
                .put("banned-permanent-message", "Permanently banned notice")
                .put("unbanned-message", "Unbanned notice");
        PlaceholderServiceImpl placeholders = new PlaceholderServiceImpl();
        CommandHelper helper = new CommandHelper(messages, placeholders, proxy, Locale.ENGLISH);
        sender = new FakeColoredMessageSender();
        handler = new BanCommandHandler(
                playerService, helper,
                new PlayerActionService(sender, placeholders), messages);
    }

    @AfterEach
    void tearDown() {
        if (db != null) {
            db.close();
        }
    }

    private void seedPlayers() {
        playerMapper.insertPlayerRecord(TestPlayers.uuidOf("Alice"), "Alice");
        playerMapper.insertPlayerRecord(TestPlayers.uuidOf("Bob"), "Bob");
        playerMapper.insertPlayerRecord(TestPlayers.uuidOf("Carol"), "Carol");
        TestPlayers.online(proxy, "Alice", "lobby");
        TestPlayers.online(proxy, "Bob", "lobby");
    }

    @Test
    void consoleCanTemporarilyBanAnOnlinePlayer() {
        seedPlayers();
        FakeCommandSource console = FakeCommandSource.console();

        assertTrue(handler.execute(console, new String[]{"ban", "alice", "10m"}));

        assertEquals(List.of("§aBanned Alice for 10m§r"), console.messages);
        BanStatus status = playerService.getBanStatus(TestPlayers.uuidOf("Alice")).orElseThrow();
        assertFalse(status.permanent());
        long remaining = status.remaining().toMillis();
        assertTrue(remaining > 0L && remaining <= 600_000L,
                "remaining should count down from 10m, was " + remaining + "ms");
        UPlayer alice = proxy.getPlayer("Alice").orElseThrow();
        assertEquals(List.of("Banned notice 10m"), sender.playerMessageTexts(alice));
    }

    @Test
    void repeatedTimedBansStackRemainingDuration() {
        seedPlayers();
        FakeCommandSource console = FakeCommandSource.console();
        UUID alice = TestPlayers.uuidOf("Alice");

        assertTrue(handler.execute(console, new String[]{"ban", "Alice", "10m"}));
        console.messages.clear();
        sender.playerMessages.clear();
        assertTrue(handler.execute(console, new String[]{"ban", "Alice", "5m"}));

        assertTrue(console.messages.get(0).contains("Extended Alice by 5m; remaining "),
                "unexpected message: " + console.messages.get(0));
        BanStatus status = playerService.getBanStatus(alice).orElseThrow();
        long remaining = status.remaining().toMillis();
        assertTrue(remaining > Duration.ofMinutes(14).toMillis()
                        && remaining <= Duration.ofMinutes(15).toMillis(),
                "remaining should stack to about 15m, was " + remaining + "ms");
        UPlayer onlineAlice = proxy.getPlayer("Alice").orElseThrow();
        assertTrue(sender.playerMessageTexts(onlineAlice).get(0).startsWith("Banned notice "));
    }

    @Test
    void timedBanDoesNotDowngradePermanentBan() {
        seedPlayers();
        FakeCommandSource console = FakeCommandSource.console();
        UUID alice = TestPlayers.uuidOf("Alice");
        playerService.banPlayerPermanently(alice);
        sender.playerMessages.clear();

        assertTrue(handler.execute(console, new String[]{"ban", "Alice", "5m"}));

        assertEquals(List.of("§aBanned Alice forever§r"), console.messages);
        assertTrue(playerService.getBanStatus(alice).orElseThrow().permanent());
        UPlayer onlineAlice = proxy.getPlayer("Alice").orElseThrow();
        assertTrue(sender.playerMessageTexts(onlineAlice).isEmpty());
    }

    @Test
    void banningAnOnlinePlayerPermanentlyNotifiesTheTarget() {
        seedPlayers();
        FakeCommandSource console = FakeCommandSource.console();

        assertTrue(handler.execute(console, new String[]{"ban", "Alice"}));

        UPlayer alice = proxy.getPlayer("Alice").orElseThrow();
        assertEquals(List.of("Permanently banned notice"), sender.playerMessageTexts(alice));
    }

    @Test
    void omittedDurationCreatesAPermanentBanForAnOfflinePlayer() {
        seedPlayers();
        FakeCommandSource console = FakeCommandSource.console();

        assertTrue(handler.execute(console, new String[]{"ban", "carol"}));

        assertEquals(List.of("§aBanned Carol forever§r"), console.messages);
        assertTrue(playerService.getBanStatus(TestPlayers.uuidOf("Carol")).orElseThrow().permanent());
    }

    @Test
    void invalidDurationAndMissingPlayerAreReported() {
        seedPlayers();
        FakeCommandSource console = FakeCommandSource.console();

        assertFalse(handler.execute(console, new String[]{"ban", "Alice", "nope"}));
        assertEquals(List.of("§cBad duration nope§r"), console.messages);
        assertTrue(playerService.getBanStatus(TestPlayers.uuidOf("Alice")).isEmpty());

        console.messages.clear();
        assertFalse(handler.execute(console, new String[]{"ban", "Alice", "-5m"}));
        assertEquals(List.of("§cBad duration -5m§r"), console.messages);

        console.messages.clear();
        assertFalse(handler.execute(console, new String[]{"ban", "Ghost", "1h"}));
        assertEquals(List.of("§cMissing Ghost§r"), console.messages);
    }

    @Test
    void argumentCountAndSelfTargetingAreRejected() {
        seedPlayers();
        FakeCommandSource console = FakeCommandSource.console();

        assertFalse(handler.execute(console, new String[]{"ban"}));
        assertEquals(List.of("§cArgs§r", "Usage ban"), console.messages);

        console.messages.clear();
        FakeCommandSource alice = FakeCommandSource.player(
                "Alice", TestPlayers.uuidOf("Alice"), Locale.ENGLISH);
        assertFalse(handler.execute(alice, new String[]{"ban", "alice", "1h"}));
        assertEquals(List.of("§cSelf§r"), alice.messages);
        assertTrue(playerService.getBanStatus(TestPlayers.uuidOf("Alice")).isEmpty());
    }

    @Test
    void unbanRemovesAnActiveBanAndRejectsRepeatedUnban() {
        seedPlayers();
        UUID alice = TestPlayers.uuidOf("Alice");
        playerService.banPlayerPermanently(alice);
        FakeCommandSource console = FakeCommandSource.console();

        assertTrue(handler.execute(console, new String[]{"unban", "ALICE"}));
        assertEquals(List.of("§aUnbanned Alice§r"), console.messages);
        assertTrue(playerService.getBanStatus(alice).isEmpty());
        UPlayer onlineAlice = proxy.getPlayer("Alice").orElseThrow();
        assertEquals(List.of("Unbanned notice"), sender.playerMessageTexts(onlineAlice));
        assertEquals(WColor.GREEN, sender.playerMessages.get(0).color());

        console.messages.clear();
        sender.playerMessages.clear();
        assertFalse(handler.execute(console, new String[]{"unban", "Alice"}));
        assertEquals(List.of("§cNot banned Alice§r"), console.messages);
        assertTrue(sender.playerMessageTexts(onlineAlice).isEmpty());
    }

    @Test
    void banListShowsPermanentFirstThenTimedWithoutIdsOrExpiredRows() {
        seedPlayers();
        FakeCommandSource console = FakeCommandSource.console();

        assertTrue(handler.execute(console, new String[]{"ban", "list"}));
        assertEquals(List.of("No bans"), console.messages);

        console.messages.clear();
        playerService.banPlayer(TestPlayers.uuidOf("Alice"), java.time.Duration.ofMinutes(10));
        playerService.banPlayerPermanently(TestPlayers.uuidOf("Bob"));
        assertTrue(handler.execute(console, new String[]{"ban", "LIST"}));

        assertEquals("Bans (2) | Player | Remaining time (- = permanent)", console.messages.get(0));
        assertEquals("Bob | -", console.messages.get(1));
        assertTrue(console.messages.get(2).matches("Alice \\| .+"),
                "unexpected timed ban line: " + console.messages.get(2));
    }

    @Test
    void banListRejectsExtraArguments() {
        seedPlayers();
        FakeCommandSource console = FakeCommandSource.console();

        assertFalse(handler.execute(console, new String[]{"ban", "list", "extra"}));
        assertEquals(List.of("§cArgs§r", "Usage ban list"), console.messages);
    }

    @Test
    void unbanValidatesArgumentsAndUnknownPlayers() {
        seedPlayers();
        FakeCommandSource console = FakeCommandSource.console();

        assertFalse(handler.execute(console, new String[]{"unban"}));
        assertEquals(List.of("§cArgs§r", "Usage unban"), console.messages);

        console.messages.clear();
        assertFalse(handler.execute(console, new String[]{"unban", "Ghost"}));
        assertEquals(List.of("§cMissing Ghost§r"), console.messages);
    }

    @Test
    void tabCompletionSuggestsOnlinePlayersAndDurationPresets() {
        seedPlayers();
        FakeCommandSource console = FakeCommandSource.console();

        assertEquals(List.of("list", "Alice", "Bob"),
                handler.tabComplete(console, new String[]{"ban", ""}));
        assertEquals(List.of("list"), handler.tabComplete(console, new String[]{"ban", "l"}));
        assertEquals(List.of("Alice"), handler.tabComplete(console, new String[]{"ban", "a"}));
        assertEquals(List.of("Alice", "Bob"),
                handler.tabComplete(console, new String[]{"unban", ""}));
        playerService.banPlayerPermanently(TestPlayers.uuidOf("Carol"));
        assertEquals(List.of("Carol", "Alice", "Bob"),
                handler.tabComplete(console, new String[]{"unban", ""}));
        assertEquals(List.of("1m", "1h", "1d", "1mo", "1y"),
                handler.tabComplete(console, new String[]{"ban", "Alice", "1"}));
        assertTrue(handler.tabComplete(console, new String[]{"ban", "list", ""}).isEmpty());
        assertTrue(handler.tabComplete(console, new String[]{"ban", "Alice", "", "extra"}).isEmpty());
        assertTrue(handler.tabComplete(console, new String[]{"unban", "Alice", ""}).isEmpty());
    }
}

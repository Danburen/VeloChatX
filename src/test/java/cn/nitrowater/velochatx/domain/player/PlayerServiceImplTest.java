package cn.nitrowater.velochatx.domain.player;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import cn.nitrowater.velochatx.domain.player.infra.PlayerBanMapper;
import cn.nitrowater.velochatx.domain.player.infra.PlayerBlockedMapper;
import cn.nitrowater.velochatx.domain.player.infra.PlayerMapper;
import cn.nitrowater.velochatx.domain.player.infra.PlayerStatusMapper;
import cn.nitrowater.velochatx.mapper.migration.V001__CreatePlayerTables;
import cn.nitrowater.velochatx.mapper.migration.V002__CreateIgnoreRejectTables;
import cn.nitrowater.velochatx.mapper.migration.V003__CreateRemoteTables;
import cn.nitrowater.velochatx.testsupport.FakePermissionService;
import cn.nitrowater.velochatx.testsupport.FakeSchedulerService;
import cn.nitrowater.velochatx.testsupport.FakeWProxyServer;
import cn.nitrowater.velochatx.testsupport.MutableClock;
import cn.nitrowater.velochatx.testsupport.TestPlayers;
import cn.nitrowater.waterapi.domain.infra.io.database.H2DataBase;
import cn.nitrowater.waterapi.domain.infra.io.database.migration.MigrationManager;
import cn.nitrowater.waterapi.domain.model.UPlayer;

import java.io.File;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Persistence-backed {@link PlayerServiceImpl} tests: first join / rename, attribution hydration,
 * block and chat-offline round trips, cache eviction and graceful DB-failure degradation.
 */
class PlayerServiceImplTest {

    private H2DataBase db;
    private PlayerMapper playerMapper;
    private PlayerStatusMapper statusMapper;
    private PlayerBlockedMapper blockedMapper;
    private PlayerBanMapper banMapper;
    private PlayerServiceImpl service;
    private FakeWProxyServer proxy;

    private static H2DataBase freshDatabase() throws Exception {
        File dbFile = File.createTempFile("velochatx-player-service", ".db");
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
        statusMapper = new PlayerStatusMapper(db);
        blockedMapper = new PlayerBlockedMapper(db);
        banMapper = new PlayerBanMapper(db);
        service = new PlayerServiceImpl(new FakePermissionService(), playerMapper, statusMapper,
                blockedMapper, banMapper);
        proxy = new FakeWProxyServer();
    }

    @AfterEach
    void tearDown() {
        if (db != null) {
            db.close();
        }
    }

    private UPlayer player(String name) {
        return TestPlayers.create(proxy, name, "lobby", Locale.ENGLISH);
    }

    /** A player whose UUID is fixed but whose login name changed (name change on the platform). */
    private UPlayer renamed(UUID uuid, String newName) {
        return new UPlayer(
                new TestPlayers.NativePlayer(uuid, newName, Locale.ENGLISH, "lobby"),
                TestPlayers.STRATEGY, proxy);
    }

    @Test
    void firstJoinInsertsAndSubsequentJoinsReportExistingPlayer() {
        UPlayer alice = player("Alice");

        assertFalse(service.storeOrUpdatePlayerBaseInfo(alice));
        assertEquals("Alice", playerMapper.getPlayerName(alice.getUuid()));
        assertTrue(service.storeOrUpdatePlayerBaseInfo(alice));
    }

    @Test
    void renameIsPersistedAndReportedAsExisting() {
        UPlayer alice = player("Alice");
        service.storeOrUpdatePlayerBaseInfo(alice);

        assertTrue(service.storeOrUpdatePlayerBaseInfo(renamed(alice.getUuid(), "Alice2")));

        assertEquals("Alice2", playerMapper.getPlayerName(alice.getUuid()));
        assertTrue(playerMapper.getPlayerMap().containsKey("Alice2"));
        assertFalse(playerMapper.getPlayerMap().containsKey("Alice"));
    }

    @Test
    void attributionHydratesBlockedListAndChatOfflineFromTheDatabase() {
        UUID alice = UUID.randomUUID();
        UUID bob = UUID.randomUUID();
        playerMapper.insertPlayerRecord(alice, "Alice");
        playerMapper.insertPlayerRecord(bob, "Bob");
        blockedMapper.addBlock(alice, bob);
        statusMapper.updateChatOffline(alice, true);

        PlayerAttribution attrs = service.getOrCreateAttrs(alice);

        assertTrue(attrs.isChatOffLine());
        assertTrue(attrs.isBlocked(bob));
        assertFalse(attrs.isBlocked(UUID.randomUUID()));
    }

    @Test
    void blockAndUnblockMutateCacheAndDatabase() {
        UUID alice = UUID.randomUUID();
        UUID bob = UUID.randomUUID();
        playerMapper.insertPlayerRecord(alice, "Alice");
        playerMapper.insertPlayerRecord(bob, "Bob");

        service.blockPlayer(alice, bob);
        assertTrue(service.getOrCreateAttrs(alice).isBlocked(bob));
        assertTrue(blockedMapper.isBlocking(alice, bob));

        // Evict the cache: the next read must come from the database.
        service.removePlayer(alice);
        assertTrue(service.getPlayerAttribution(alice).isEmpty());
        assertTrue(service.getOrCreateAttrs(alice).isBlocked(bob));

        service.unblockPlayer(alice, bob);
        assertFalse(blockedMapper.isBlocking(alice, bob));
        service.removePlayer(alice);
        assertFalse(service.getOrCreateAttrs(alice).isBlocked(bob));
    }

    @Test
    void chatOfflineMutatesCacheAndDatabase() {
        UUID alice = UUID.randomUUID();
        playerMapper.insertPlayerRecord(alice, "Alice");

        service.setChatOffline(alice, true);
        assertTrue(service.getOrCreateAttrs(alice).isChatOffLine());
        assertTrue(statusMapper.isChatOffline(alice));

        service.removePlayer(alice);
        assertTrue(service.getOrCreateAttrs(alice).isChatOffLine());

        service.setChatOffline(alice, false);
        assertFalse(statusMapper.isChatOffline(alice));
    }

    @Test
    void leaveTimeIsPersisted() {
        UUID alice = UUID.randomUUID();
        playerMapper.insertPlayerRecord(alice, "Alice");

        service.updateLeaveTime(alice, 1_700_000_000_000L);

        assertNotNull(statusMapper.findById(alice.toString()).orElseThrow().getLeftTime());
    }

    @Test
    void onlineAttributionsExposeOnlyCachedEntries() {
        UUID alice = UUID.randomUUID();
        UUID bob = UUID.randomUUID();
        PlayerAttribution attrs = service.getOrCreateAttrs(alice);

        assertEquals(Map.of(alice, attrs), service.getOnlinePlayerAttributions());
        assertFalse(service.getOnlinePlayerAttributions().containsKey(bob));
    }

    @Test
    void unknownPlayerAndClosedDatabaseDegradeToEmpty() {
        UPlayer alice = player("Alice");
        service.storeOrUpdatePlayerBaseInfo(alice);
        assertTrue(service.getPlayerName(UUID.randomUUID()).isEmpty());

        db.close();
        db = null;

        assertTrue(service.getPlayerName(alice.getUuid()).isEmpty());
    }

    @Test
    void migrationsAreIdempotent() {
        int executedAgain = new MigrationManager(db, List.of(
                new V001__CreatePlayerTables(),
                new V002__CreateIgnoreRejectTables(),
                new V003__CreateRemoteTables()
        )).migrate();

        assertEquals(0, executedAgain);
        UPlayer alice = player("Alice");
        assertFalse(service.storeOrUpdatePlayerBaseInfo(alice));
        assertEquals("Alice", service.getPlayerName(alice.getUuid()).orElseThrow());
    }

    @Test
    void findPlayerUuidByNameIsCaseInsensitiveAndWorksOffline() {
        UUID alice = UUID.randomUUID();
        playerMapper.insertPlayerRecord(alice, "Alice");

        assertEquals(java.util.Optional.of(alice), service.findPlayerUuidByName("alice"));
        assertEquals(java.util.Optional.of(alice), service.findPlayerUuidByName(" ALICE "));
        assertTrue(service.findPlayerUuidByName("missing").isEmpty());
        assertTrue(service.findPlayerUuidByName(" ").isEmpty());
    }

    @Test
    void timedBanRoundTripsThroughDatabaseAndCanBeRemoved() {
        UUID alice = UUID.randomUUID();
        playerMapper.insertPlayerRecord(alice, "Alice");
        MutableClock clock = new MutableClock(1_000_000L);
        PlayerServiceImpl timed = new PlayerServiceImpl(new FakePermissionService(), playerMapper,
                statusMapper, blockedMapper, banMapper, clock);

        Instant expiresAt = timed.banPlayer(alice, Duration.ofMinutes(10));

        assertEquals(Instant.ofEpochMilli(1_600_000L), expiresAt);
        BanStatus status = timed.getBanStatus(alice).orElseThrow();
        assertFalse(status.permanent());
        assertEquals(Duration.ofMinutes(10), status.remaining());

        // A fresh service instance reads the persisted row.
        PlayerServiceImpl reloaded = new PlayerServiceImpl(new FakePermissionService(), playerMapper,
                statusMapper, blockedMapper, banMapper, clock);
        assertEquals(Duration.ofMinutes(10), reloaded.getBanStatus(alice).orElseThrow().remaining());
        assertTrue(reloaded.unbanPlayer(alice));
        assertTrue(reloaded.getBanStatus(alice).isEmpty());
        assertFalse(reloaded.unbanPlayer(alice));
    }

    @Test
    void temporaryBanExpiresAndCleansUpItsRow() {
        UUID alice = UUID.randomUUID();
        playerMapper.insertPlayerRecord(alice, "Alice");
        MutableClock clock = new MutableClock(5_000L);
        PlayerServiceImpl timed = new PlayerServiceImpl(new FakePermissionService(), playerMapper,
                statusMapper, blockedMapper, banMapper, clock);

        timed.banPlayer(alice, Duration.ofSeconds(30));
        clock.advance(Duration.ofSeconds(29));
        assertEquals(Duration.ofSeconds(1), timed.getBanStatus(alice).orElseThrow().remaining());

        clock.advance(Duration.ofSeconds(1));
        assertTrue(timed.getBanStatus(alice).isEmpty());
        assertTrue(banMapper.findById(alice.toString()).isEmpty());
        assertFalse(timed.unbanPlayer(alice));
    }

    @Test
    void permanentBanHasNoExpiryAndIsRemovedByUnban() {
        UUID alice = UUID.randomUUID();
        playerMapper.insertPlayerRecord(alice, "Alice");

        service.banPlayerPermanently(alice);

        BanStatus status = service.getBanStatus(alice).orElseThrow();
        assertTrue(status.permanent());
        assertNull(status.remaining());
        assertTrue(service.unbanPlayer(alice));
        assertTrue(service.getBanStatus(alice).isEmpty());
    }

    @Test
    void banningAgainReplacesThePreviousBan() {
        UUID alice = UUID.randomUUID();
        playerMapper.insertPlayerRecord(alice, "Alice");

        service.banPlayer(alice, Duration.ofHours(1));
        service.banPlayerPermanently(alice);

        BanStatus status = service.getBanStatus(alice).orElseThrow();
        assertTrue(status.permanent());
        assertNull(banMapper.findById(alice.toString()).orElseThrow().getExpiresAt());
    }

    @Test
    void invalidBanDurationsAreRejected() {
        UUID alice = UUID.randomUUID();
        playerMapper.insertPlayerRecord(alice, "Alice");

        assertThrows(IllegalArgumentException.class, () -> service.banPlayer(alice, Duration.ZERO));
        assertThrows(IllegalArgumentException.class, () -> service.banPlayer(alice, Duration.ofSeconds(-1)));
        assertThrows(IllegalArgumentException.class, () -> service.banPlayer(alice, null));
        assertTrue(service.getBanStatus(alice).isEmpty());
    }

    @Test
    void banStatusDegradesToNotBannedWhenDatabaseIsClosed() {
        UUID alice = UUID.randomUUID();
        playerMapper.insertPlayerRecord(alice, "Alice");
        service.banPlayerPermanently(alice);

        db.close();
        db = null;

        assertTrue(service.getBanStatus(alice).isEmpty());
    }

    @Test
    void listActiveBansReturnsNamesInDisplayOrderAndSkipsExpired() {
        UUID alice = UUID.randomUUID();
        UUID bob = UUID.randomUUID();
        UUID carol = UUID.randomUUID();
        playerMapper.insertPlayerRecord(alice, "Alice");
        playerMapper.insertPlayerRecord(bob, "Bob");
        playerMapper.insertPlayerRecord(carol, "Carol");
        MutableClock clock = new MutableClock(1_000L);
        PlayerServiceImpl timed = new PlayerServiceImpl(new FakePermissionService(), playerMapper,
                statusMapper, blockedMapper, banMapper, clock);

        timed.banPlayer(alice, Duration.ofSeconds(30));
        timed.banPlayerPermanently(bob);
        timed.banPlayer(carol, Duration.ofSeconds(10));
        clock.advance(Duration.ofSeconds(10));

        List<BanEntry> entries = timed.listActiveBans();
        assertEquals(2, entries.size());
        assertEquals(bob, entries.get(0).uuid());
        assertEquals("Bob", entries.get(0).playerName());
        assertTrue(entries.get(0).status().permanent());
        assertEquals(alice, entries.get(1).uuid());
        assertEquals("Alice", entries.get(1).playerName());
        assertEquals(Duration.ofSeconds(20), entries.get(1).status().remaining());
    }

    @Test
    void listActiveBansDegradesToEmptyWhenDatabaseIsClosed() {
        UUID alice = UUID.randomUUID();
        playerMapper.insertPlayerRecord(alice, "Alice");
        service.banPlayerPermanently(alice);

        db.close();
        db = null;

        assertTrue(service.listActiveBans().isEmpty());
    }

    @Test
    void banCleanupWatchdogDeletesOnlyExpiredTimedBans() {
        UUID alice = UUID.randomUUID();
        UUID bob = UUID.randomUUID();
        UUID carol = UUID.randomUUID();
        playerMapper.insertPlayerRecord(alice, "Alice");
        playerMapper.insertPlayerRecord(bob, "Bob");
        playerMapper.insertPlayerRecord(carol, "Carol");
        MutableClock clock = new MutableClock(10_000L);
        FakeSchedulerService scheduler = new FakeSchedulerService();
        PlayerServiceImpl watched = new PlayerServiceImpl(new FakePermissionService(), playerMapper,
                statusMapper, blockedMapper, banMapper, clock, scheduler);

        watched.start();
        assertEquals(1, scheduler.tasks.size());
        FakeSchedulerService.Task task = scheduler.lastTask();
        assertEquals(30L, task.delay());
        assertEquals(30L, task.period());
        assertEquals(TimeUnit.SECONDS, task.timeUnit());

        watched.banPlayer(alice, Duration.ofSeconds(5));
        watched.banPlayerPermanently(bob);
        watched.banPlayer(carol, Duration.ofSeconds(60));

        clock.advance(Duration.ofSeconds(5));
        task.run();

        assertTrue(banMapper.findById(alice.toString()).isEmpty());
        assertTrue(banMapper.findById(bob.toString()).isPresent());
        assertTrue(banMapper.findById(carol.toString()).isPresent());
        assertEquals(Duration.ofSeconds(55L), watched.getBanStatus(carol).orElseThrow().remaining());

        watched.stop();
        assertTrue(task.isCancelled());
        watched.start();
        assertEquals(2, scheduler.tasks.size());
        watched.stop();
    }

    @Test
    void banCleanupDegradesWhenDatabaseIsClosed() {
        UUID alice = UUID.randomUUID();
        playerMapper.insertPlayerRecord(alice, "Alice");
        service.banPlayer(alice, Duration.ofSeconds(1));

        db.close();
        db = null;

        assertEquals(0, service.cleanupExpiredBans());
    }
}

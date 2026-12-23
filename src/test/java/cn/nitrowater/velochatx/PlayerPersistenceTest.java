package cn.nitrowater.velochatx;

import org.junit.jupiter.api.Test;
import cn.nitrowater.velochatx.domain.player.infra.PlayerBan;
import cn.nitrowater.velochatx.domain.player.infra.PlayerBanMapper;
import cn.nitrowater.velochatx.domain.player.infra.PlayerBlockedMapper;
import cn.nitrowater.velochatx.domain.player.infra.PlayerMapper;
import cn.nitrowater.velochatx.domain.player.infra.PlayerStatusMapper;
import cn.nitrowater.velochatx.mapper.migration.V001__CreatePlayerTables;
import cn.nitrowater.velochatx.mapper.migration.V002__CreateIgnoreRejectTables;
import cn.nitrowater.velochatx.mapper.migration.V003__CreateRemoteTables;
import cn.nitrowater.waterapi.domain.infra.io.database.H2DataBase;
import cn.nitrowater.waterapi.domain.infra.io.database.migration.MigrationManager;

import java.io.File;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end persistence test: migrations + player/status/blocked/ban mappers.
 * <p>
 * Guards the fix where {@code insertPlayerRecord} still wrote to the
 * {@code player_ban_list} table that migration V002 drops.
 * </p>
 */
class PlayerPersistenceTest {

    private static H2DataBase freshDatabase() throws Exception {
        File dbFile = File.createTempFile("velochatx-test", ".db");
        assertTrue(dbFile.delete());
        H2DataBase db = new H2DataBase(dbFile);
        new MigrationManager(db, List.of(
                new V001__CreatePlayerTables(),
                new V002__CreateIgnoreRejectTables(),
                new V003__CreateRemoteTables()
        )).migrate();
        return db;
    }

    @Test
    void firstJoinAndBlockedRelationsWorkEndToEnd() throws Exception {
        H2DataBase db = freshDatabase();
        try {
            PlayerMapper playerMapper = new PlayerMapper(db);
            PlayerStatusMapper statusMapper = new PlayerStatusMapper(db);
            PlayerBlockedMapper blockedMapper = new PlayerBlockedMapper(db);

            UUID alice = UUID.randomUUID();
            UUID bob = UUID.randomUUID();

            // First join must insert player + status only (player_ban_list no longer exists).
            assertDoesNotThrow(() -> playerMapper.insertPlayerRecord(alice, "Alice"));
            playerMapper.insertPlayerRecord(bob, "Bob");

            assertEquals("Alice", playerMapper.getPlayerName(alice));
            playerMapper.updatePlayerName(alice, "Alice2");
            assertEquals("Alice2", playerMapper.getPlayerName(alice));
            assertTrue(playerMapper.getPlayerMap().containsKey("Alice2"));

            // Status
            statusMapper.updateChatOffline(alice, true);
            assertTrue(statusMapper.isChatOffline(alice));
            statusMapper.updateLeftTime(alice, new Timestamp(System.currentTimeMillis()));
            statusMapper.updateChatOffline(alice, false);
            assertFalse(statusMapper.isChatOffline(alice));

            // Blocked junction (MERGE must be idempotent)
            blockedMapper.addBlock(alice, bob);
            blockedMapper.addBlock(alice, bob);
            assertTrue(blockedMapper.isBlocking(alice, bob));
            assertEquals(Set.of(bob), blockedMapper.getBlockedList(alice));
            assertFalse(blockedMapper.isBlocking(bob, alice));

            blockedMapper.removeBlock(alice, bob);
            assertFalse(blockedMapper.isBlocking(alice, bob));

            // Bans: one row per player, MERGE replaces timed with permanent and back.
            PlayerBanMapper banMapper = new PlayerBanMapper(db);
            Instant firstExpiry = Instant.ofEpochMilli(1_700_000_000_000L);
            banMapper.save(alice, firstExpiry);
            assertEquals(firstExpiry,
                    banMapper.findById(alice.toString()).orElseThrow().getExpiresAt());
            banMapper.save(alice, null);
            assertNull(banMapper.findById(alice.toString()).orElseThrow().getExpiresAt());
            Instant secondExpiry = Instant.ofEpochMilli(1_800_000_000_000L);
            banMapper.save(alice, secondExpiry);
            assertEquals(secondExpiry,
                    banMapper.findById(alice.toString()).orElseThrow().getExpiresAt());
            // Batch cleanup removes only timed rows at or before the cutoff, never permanent bans.
            banMapper.save(alice, Instant.ofEpochMilli(1_000L));
            banMapper.save(bob, Instant.ofEpochMilli(2_000L));
            assertEquals(0, banMapper.deleteExpired(Instant.ofEpochMilli(999L)));
            assertEquals(1, banMapper.deleteExpired(Instant.ofEpochMilli(1_000L)));
            assertTrue(banMapper.findById(alice.toString()).isEmpty());
            assertTrue(banMapper.findById(bob.toString()).isPresent());
            banMapper.save(alice, null);
            assertEquals(1, banMapper.deleteExpired(Instant.ofEpochMilli(4_000L)));
            assertTrue(banMapper.findById(alice.toString()).isPresent());
            assertTrue(banMapper.findById(bob.toString()).isEmpty());
            assertEquals(1, banMapper.delete(alice.toString()));
            assertTrue(banMapper.findById(alice.toString()).isEmpty());
            // Active ban listing: permanent first, then soonest expiry; expired rows are skipped.
            banMapper.save(alice, Instant.ofEpochMilli(3_000L));
            banMapper.save(bob, null);
            assertEquals(List.of(bob.toString(), alice.toString()),
                    banMapper.findActive(Instant.ofEpochMilli(2_000L)).stream().map(PlayerBan::getUuid).toList());
            assertEquals(List.of(bob.toString()),
                    banMapper.findActive(Instant.ofEpochMilli(3_000L)).stream().map(PlayerBan::getUuid).toList());
        } finally {
            db.close();
        }
    }
}

package cn.nitrowater.velochatx.domain.player.infra;

import cn.nitrowater.waterapi.domain.infra.io.database.BaseMapper;
import cn.nitrowater.waterapi.domain.infra.io.database.Database;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Mapper for the {@code player_ban} table.
 *
 * @author Danburen
 * @since 2.1.1
 */
public class PlayerBanMapper extends BaseMapper<PlayerBan, String> {

    public PlayerBanMapper(Database database) {
        super(database);
    }

    @Override
    public Optional<PlayerBan> findById(String uuid) {
        String sql = "SELECT uuid, expires_at FROM player_ban WHERE uuid = ?";
        return executeQuery(sql, new Object[]{uuid}, rs -> {
            if (rs.next()) {
                long expiresAt = rs.getLong("expires_at");
                Long value = rs.wasNull() ? null : expiresAt;
                return Optional.of(PlayerBan.builder()
                        .uuid(rs.getString("uuid"))
                        .expiresAt(value)
                        .build());
            }
            return Optional.empty();
        });
    }

    @Override
    public int insert(PlayerBan entity) {
        String sql = "INSERT INTO player_ban (uuid, expires_at) VALUES (?, ?)";
        return executeUpdateWithCount(sql, new Object[]{entity.getUuid(), entity.getExpiresAt()});
    }

    @Override
    public int update(PlayerBan entity) {
        String sql = "UPDATE player_ban SET expires_at = ? WHERE uuid = ?";
        return executeUpdateWithCount(sql, new Object[]{entity.getExpiresAt(), entity.getUuid()});
    }

    @Override
    public int delete(String uuid) {
        String sql = "DELETE FROM player_ban WHERE uuid = ?";
        return executeUpdateWithCount(sql, new Object[]{uuid});
    }

    /**
     * Insert or replace a player's ban expiration.
     *
     * @param uuid      player UUID
     * @param expiresAt ban expiration time in epoch milliseconds, or {@code null} for permanent
     */
    public void save(UUID uuid, Long expiresAt) {
        String sql = "MERGE INTO player_ban (uuid, expires_at) KEY (uuid) VALUES (?, ?)";
        executeUpdate(sql, new Object[]{uuid.toString(), expiresAt});
    }

    /**
     * Delete timed bans whose expiration is at or before the given instant.
     * Permanent bans ({@code expires_at IS NULL}) are never touched.
     *
     * @param nowMillis current time in epoch milliseconds
     * @return number of expired ban rows removed
     */
    public int deleteExpired(long nowMillis) {
        String sql = "DELETE FROM player_ban WHERE expires_at IS NOT NULL AND expires_at <= ?";
        return executeUpdateWithCount(sql, new Object[]{nowMillis});
    }

    /**
     * List active bans (non-expired timed bans and permanent bans), with permanent bans
     * first and timed bans ordered by soonest expiration.
     *
     * @param nowMillis current time in epoch milliseconds
     * @return active ban rows in display order
     */
    public List<PlayerBan> findActive(long nowMillis) {
        String sql = "SELECT uuid, expires_at FROM player_ban "
                + "WHERE expires_at IS NULL OR expires_at > ? "
                + "ORDER BY CASE WHEN expires_at IS NULL THEN 0 ELSE 1 END, expires_at ASC";
        return executeQuery(sql, new Object[]{nowMillis}, rs -> {
            List<PlayerBan> bans = new ArrayList<>();
            while (rs.next()) {
                long expiresAt = rs.getLong("expires_at");
                Long value = rs.wasNull() ? null : expiresAt;
                bans.add(PlayerBan.builder()
                        .uuid(rs.getString("uuid"))
                        .expiresAt(value)
                        .build());
            }
            return bans;
        });
    }
}

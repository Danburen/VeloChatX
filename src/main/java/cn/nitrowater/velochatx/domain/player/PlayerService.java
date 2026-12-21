package cn.nitrowater.velochatx.domain.player;

import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholdersContributor;
import cn.nitrowater.waterapi.domain.shared.service.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Service interface for managing player data and attributes.
 *
 * @author Danburen
 * @see PlayerServiceImpl
 * @since 2.1.0
 */
public interface PlayerService extends Service, PlaceholdersContributor {

    /**
     * Store or update player record in database.
     *
     * @param player the player to store or update
     * @return {@code true} if player already existed, {@code false} if newly created
     */
    boolean storeOrUpdatePlayerBaseInfo(UPlayer player);

    /**
     * Get player's attribution (blocked list, chat offline status).
     *
     * @param uuid the player's UUID
     * @return player attribution, or empty if not found
     */
    Optional<PlayerAttribution> getPlayerAttribution(UUID uuid);

    /**
     * Update player's last leave time.
     *
     * @param uuid the player's UUID
     * @param time leave time in milliseconds
     */
    void updateLeaveTime(UUID uuid, long time);

    /**
     * Get all online players' attributions.
     *
     * @return map of UUID to attribution
     */
    Map<UUID, PlayerAttribution> getOnlinePlayerAttributions();

    /**
     * Get or create player attribution.
     *
     * @param uuid the player's UUID
     * @return player attribution
     */
    PlayerAttribution getOrCreateAttrs(UUID uuid);

    /**
     * Drop the cached attribution for a player (called on disconnect).
     * <p>The next {@link #getOrCreateAttrs(UUID)} reloads it from the database.</p>
     *
     * @param uuid the player's UUID
     */
    void removePlayer(UUID uuid);

    /**
     * Stored name by UUID (works for offline players); empty when unknown or the DB is
     * unavailable — callers degrade to a placeholder instead of failing.
     *
     * @param uuid the player's UUID
     * @return the stored name, or empty
     */
    Optional<String> getPlayerName(UUID uuid);

    /**
     * Resolve a stored player UUID by name, ignoring case; works for offline players.
     *
     * @param name the player's name
     * @return the stored UUID, or empty when unknown
     */
    Optional<UUID> findPlayerUuidByName(String name);

    // === Cross-server chat ban operations ===

    /**
     * Ban a player from sending cross-server chat messages for the given duration,
     * replacing any previous ban. Banned players can still receive messages.
     *
     * @param uuid     the player's UUID
     * @param duration positive ban duration
     * @return the instant when the ban expires
     */
    Instant banPlayer(UUID uuid, Duration duration);

    /**
     * Ban a player from sending cross-server chat messages permanently,
     * replacing any previous ban.
     *
     * @param uuid the player's UUID
     */
    void banPlayerPermanently(UUID uuid);

    /**
     * Remove a player's cross-server chat ban row.
     *
     * @param uuid the player's UUID
     * @return {@code true} when an active ban existed and was removed
     */
    boolean unbanPlayer(UUID uuid);

    /**
     * Get the active cross-server chat ban for a player.
     * <p>Expired ban rows are removed and reported as not banned. Database failures
     * degrade to not banned so a broken database cannot mute every player.</p>
     *
     * @param uuid the player's UUID
     * @return active ban status, or empty when not banned
     */
    Optional<BanStatus> getBanStatus(UUID uuid);

    /**
     * List active cross-server chat bans, including offline players. Expired timed bans are
     * omitted. Database failures degrade to an empty list.
     *
     * @return active bans, permanent first then soonest expiration
     */
    List<BanEntry> listActiveBans();

    // === Block operations ===

    /**
     * Block a player.
     *
     * @param uuid       the player who blocks
     * @param targetUuid the player to block
     */
    void blockPlayer(UUID uuid, UUID targetUuid);

    /**
     * Unblock a player.
     *
     * @param uuid       the player who unblocks
     * @param targetUuid the player to unblock
     */
    void unblockPlayer(UUID uuid, UUID targetUuid);

    /**
     * Set player's chat offline status.
     *
     * @param uuid    the player's UUID
     * @param offline true to disable chat, false to enable
     */
    void setChatOffline(UUID uuid, boolean offline);
}

package cn.nitrowater.waterapi.domain.spi;

import cn.nitrowater.waterapi.domain.model.UPlayer;

import java.util.UUID;

/**
 * Platform-agnostic TabList provider interface.
 * <p>
 * Each platform (Velocity, Bukkit, BungeeCord) implements this interface
 * to provide platform-specific TabList operations.
 * </p>
 * <p>
 * This interface abstracts away the platform-specific APIs and provides
 * a unified way to manage TabList entries across different platforms.
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 * @see UPlayer
 */
public interface TabListProvider {

    /**
     * Send header and footer to a player.
     *
     * @param player the player to send to
     * @param header the header text, possibly containing § color codes
     * @param footer the footer text, possibly containing § color codes
     */
    void sendHeaderAndFooter(UPlayer player, String header, String footer);

    /**
     * Add a player to another player's tab list.
     *
     * @param source      the player to add
     * @param target      the player whose tab list to modify
     * @param displayName the display name text, possibly containing § color codes
     */
    void addEntry(UPlayer source, UPlayer target, String displayName);

    /**
     * Remove a player from another player's tab list.
     * <p>
     * Takes the source as a bare {@link UUID} so the entry of a player who just left the
     * proxy can still be removed: their {@link UPlayer} handle is no longer resolvable from
     * the proxy at that point, but the UUID still identifies the entry.
     * </p>
     *
     * @param sourceUuid the UUID of the player to remove
     * @param target     the player whose tab list to modify
     */
    void removeEntry(UUID sourceUuid, UPlayer target);

    /**
     * Update a player's display name in all tab lists.
     *
     * @param player      the player whose display name to update
     * @param displayName the new display name text, possibly containing § color codes
     */
    void updateDisplayName(UPlayer player, String displayName);
}

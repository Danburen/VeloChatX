package org.nitrowater.waterapi.domain.spi;

import org.nitrowater.waterapi.domain.model.UPlayer;

import java.util.Optional;

/**
 * Platform-agnostic permission service interface.
 * Provides access to permission data (prefix, suffix, group) from permission plugins.
 * <p>
 * Velocity implementation: {@code VelocityPermissionService}
 * Bukkit implementation: {@code BukkitPermissionService} (future)
 */
public interface PermissionService {

    /**
     * Get player's chat prefix.
     *
     * @param player target player
     * @return prefix string, empty if not available
     */
    Optional<String> getPrefix(UPlayer player);

    /**
     * Get player's chat suffix.
     *
     * @param player target player
     * @return suffix string, empty if not available
     */
    Optional<String> getSuffix(UPlayer player);

    /**
     * Get player's primary group name.
     *
     * @param player target player
     * @return group name, empty if not available
     */
    Optional<String> getGroup(UPlayer player);

    /**
     * Get the player's primary group <b>display name</b> (e.g. LuckPerms
     * {@code group display}), which may differ from the raw group key.
     *
     * @param player target player
     * @return the group display name, empty when unset (or the platform has no
     * display concept) — callers fall back to {@link #getGroup(UPlayer)}
     */
    default Optional<String> getGroupDisplay(UPlayer player) {
        return Optional.empty();
    }
}

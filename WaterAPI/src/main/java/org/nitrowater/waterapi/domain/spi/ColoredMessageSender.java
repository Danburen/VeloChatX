package org.nitrowater.waterapi.domain.spi;

import org.nitrowater.waterapi.domain.model.UServer;
import org.nitrowater.waterapi.domain.shared.common.WColor;
import org.nitrowater.waterapi.domain.shared.service.Service;
import org.nitrowater.waterapi.domain.model.Native;
import org.nitrowater.waterapi.domain.model.UPlayer;

/**
 * Low-level platform-specific message sender.
 * Handles color conversion and native platform calls.
 * <p>
 * Two modes of operation:
 * <ul>
 *   <li><b>Auto mode</b> (methods without WColor parameter): Parses and preserves § color codes in the message</li>
 *   <li><b>Unified mode</b> (methods with WColor parameter): Strips § color codes and applies the specified WColor uniformly</li>
 * </ul>
 * </p>
 * <p>
 * Velocity implementation: {@code VelocityColoredMessageSender}
 * Bukkit implementation: {@code BukkitColoredMessageSender} (future)
 * </p>
 */
public interface ColoredMessageSender extends Native, Service {

    // === Auto mode: Parse and preserve § color codes ===

    /**
     * Send a message with auto-parsed color codes.
     * § color codes in the message will be parsed and preserved.
     *
     * @param player  target player
     * @param message message with optional § color codes
     */
    void sendMessage(UPlayer player, String message);

    /**
     * Broadcast a message to all players on a specific server with auto-parsed color codes.
     * § color codes in the message will be parsed and preserved.
     *
     * @param uServer target server
     * @param message message with optional § color codes
     */
    void broadcastToServer(UServer uServer, String message);

    /**
     * Broadcast a message to all online players with auto-parsed color codes.
     * § color codes in the message will be parsed and preserved.
     *
     * @param message message with optional § color codes
     */
    void broadcastToAll(String message);

    // === Unified mode: Strip § color codes and apply WColor uniformly ===

    /**
     * Send a message with unified color.
     * § color codes in the message will be stripped, and the specified WColor will be applied uniformly.
     *
     * @param player  target player
     * @param message message (§ color codes will be stripped)
     * @param color   color to apply uniformly
     */
    void sendMessage(UPlayer player, String message, WColor color);

    /**
     * Broadcast a message to all players on a specific server with unified color.
     * § color codes in the message will be stripped, and the specified WColor will be applied uniformly.
     *
     * @param serverName target server name
     * @param message    message (§ color codes will be stripped)
     * @param color      color to apply uniformly
     */
    void broadcastToServer(String serverName, String message, WColor color);

    /**
     * Broadcast a message to all online players with unified color.
     * § color codes in the message will be stripped, and the specified WColor will be applied uniformly.
     *
     * @param message message (§ color codes will be stripped)
     * @param color   color to apply uniformly
     */
    void broadcastToAll(String message, WColor color);

    // === Component and other methods ===

    /**
     * Send a platform-native component to a player.
     *
     * @param player    target player
     * @param component platform-native component (e.g., Adventure Component)
     */
    void sendComponent(UPlayer player, Object component);

    /**
     * Show a title to a player.
     *
     * @param player  target player
     * @param main    main title text
     * @param sub     subtitle text
     * @param fadeIn  fade in time in ticks
     * @param stay    stay time in ticks
     * @param fadeOut fade out time in ticks
     */
    void showTitle(UPlayer player, String main, String sub, int fadeIn, int stay, int fadeOut);

    /**
     * Play a sound to a player.
     *
     * @param player   target player
     * @param soundKey sound resource key (e.g., "minecraft:block.note_block.pling")
     */
    void playSound(UPlayer player, String soundKey);
}

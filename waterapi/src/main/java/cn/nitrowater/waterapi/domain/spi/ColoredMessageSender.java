package cn.nitrowater.waterapi.domain.spi;

import cn.nitrowater.waterapi.domain.model.Native;
import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.model.UServer;
import cn.nitrowater.waterapi.domain.shared.common.WColor;
import cn.nitrowater.waterapi.domain.shared.service.Service;
import cn.nitrowater.waterapi.utils.render.TextRenderRequest;

/**
 * Low-level platform-specific message sender.
 * <p>
 * Auto-mode methods all take a {@link TextRenderRequest} and render it through the platform
 * {@code TextRenderService}, which resolves internal placeholders and applies the configured
 * format model (including legacy parsing/fallback). Unified-color methods strip color codes and
 * apply one {@link WColor} uniformly; they intentionally bypass format-model parsing.
 * </p>
 */
public interface ColoredMessageSender extends Native, Service {

    // === Auto mode: render request through the shared text render service ===

    /**
     * Send a rendered request to a player.
     *
     * @param player  target player
     * @param request render request carrying template, context, arguments and format model
     */
    void sendMessage(UPlayer player, TextRenderRequest request);

    /**
     * Broadcast a rendered request to all players on a specific server.
     *
     * @param uServer target server
     * @param request render request
     */
    void broadcastToServer(UServer uServer, TextRenderRequest request);

    /**
     * Broadcast a rendered request to all online players.
     *
     * @param request render request
     */
    void broadcastToAll(TextRenderRequest request);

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
     * Show a title to a player, rendering both title requests through the shared render service.
     *
     * @param player  target player
     * @param main    main title render request
     * @param sub     subtitle render request
     * @param fadeIn  fade in time in seconds
     * @param stay    stay time in seconds
     * @param fadeOut fade out time in seconds
     */
    void showTitle(UPlayer player, TextRenderRequest main, TextRenderRequest sub,
                   int fadeIn, int stay, int fadeOut);

    /**
     * Play a sound to a player.
     *
     * @param player   target player
     * @param soundKey sound resource key (e.g., "minecraft:block.note_block.pling")
     */
    void playSound(UPlayer player, String soundKey);
}

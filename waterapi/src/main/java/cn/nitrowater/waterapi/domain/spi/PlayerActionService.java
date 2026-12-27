package cn.nitrowater.waterapi.domain.spi;

import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.model.UServer;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholderContext;
import cn.nitrowater.waterapi.domain.shared.common.WColor;
import cn.nitrowater.waterapi.utils.render.TextRenderRequest;

import java.util.Map;

/**
 * High-level player action service over {@link ColoredMessageSender}.
 * <p>
 * Player-facing messages are always expressed as {@link TextRenderRequest}s (directly or via
 * the template convenience methods) so placeholder resolution and format-model parsing happen
 * in the platform text render service.
 * </p>
 */
public class PlayerActionService {

    private final ColoredMessageSender sender;

    /**
     * Create a new PlayerActionService.
     *
     * @param sender the underlying platform-specific sender
     */
    public PlayerActionService(ColoredMessageSender sender) {
        this.sender = sender;
    }

    /**
     * Send a plain message to a player.
     *
     * @param player  target player
     * @param message plain text message
     */
    public void sendMessage(UPlayer player, String message) {
        sender.sendMessage(player, TextRenderRequest.of(message, player));
    }

    /**
     * Send a colored message to a player.
     *
     * @param player  target player
     * @param message message text
     * @param color   color to apply
     */
    public void sendMessage(UPlayer player, String message, WColor color) {
        sender.sendMessage(player, message, color);
    }

    /**
     * Send a platform-native component to a player.
     *
     * @param player    target player
     * @param component platform-native component (e.g., Adventure Component)
     */
    public void sendComponent(UPlayer player, Object component) {
        sender.sendComponent(player, component);
    }

    /**
     * Send a pre-built render request to a player.
     *
     * @param player  target player
     * @param request render request carrying template, context, arguments and format model
     */
    public void sendMessage(UPlayer player, TextRenderRequest request) {
        sender.sendMessage(player, request);
    }

    /**
     * Broadcast a message to all players on a specific server.
     *
     * @param uServer target server
     * @param message message text
     */
    public void broadcastToServer(UServer uServer, String message) {
        sender.broadcastToServer(uServer, TextRenderRequest.of(message));
    }

    /**
     * Broadcast a render request to all players on a specific server.
     *
     * @param uServer target server
     * @param request render request carrying template, context, arguments and format model
     */
    public void broadcastToServer(UServer uServer, TextRenderRequest request) {
        sender.broadcastToServer(uServer, request);
    }

    /**
     * Broadcast a colored message to all players on a specific server.
     *
     * @param serverName target server name
     * @param message    message text
     * @param color      color to apply
     */
    public void broadcastToServer(String serverName, String message, WColor color) {
        sender.broadcastToServer(serverName, message, color);
    }

    /**
     * Broadcast a message to all online players.
     *
     * @param message message text
     */
    public void broadcastToAll(String message) {
        sender.broadcastToAll(TextRenderRequest.of(message));
    }

    /**
     * Broadcast a render request to all online players.
     *
     * @param request render request carrying template, context, arguments and format model
     */
    public void broadcastToAll(TextRenderRequest request) {
        sender.broadcastToAll(request);
    }

    /**
     * Broadcast a colored message to all online players.
     *
     * @param message message text
     * @param color   color to apply
     */
    public void broadcastToAll(String message, WColor color) {
        sender.broadcastToAll(message, color);
    }

    /**
     * Show a title to a player.
     *
     * @param player  target player
     * @param main    main title text
     * @param sub     subtitle text
     * @param fadeIn  fade in time in seconds
     * @param stay    stay time in seconds
     * @param fadeOut fade out time in seconds
     */
    public void showTitle(UPlayer player, String main, String sub, int fadeIn, int stay, int fadeOut) {
        sender.showTitle(player,
                TextRenderRequest.of(main, player),
                TextRenderRequest.of(sub, player),
                fadeIn, stay, fadeOut);
    }

    /**
     * Show a title to a player from pre-built render requests.
     *
     * @param player  target player
     * @param main    main title render request
     * @param sub     subtitle render request
     * @param fadeIn  fade in time in seconds
     * @param stay    stay time in seconds
     * @param fadeOut fade out time in seconds
     */
    public void showTitle(UPlayer player, TextRenderRequest main, TextRenderRequest sub,
                          int fadeIn, int stay, int fadeOut) {
        sender.showTitle(player, main, sub, fadeIn, stay, fadeOut);
    }

    /**
     * Play a sound to a player.
     *
     * @param player   target player
     * @param soundKey sound resource key (e.g., "minecraft:block.note_block.pling")
     */
    public void playSound(UPlayer player, String soundKey) {
        sender.playSound(player, soundKey);
    }

    // === Placeholder convenience methods ===

    /**
     * Send a message with placeholder resolution.
     *
     * @param player   target player
     * @param template message template with {xxx} placeholders
     * @param context  placeholder context
     */
    public void sendMessage(UPlayer player, String template, PlaceholderContext context) {
        sender.sendMessage(player, requestFor(template, context, null));
    }

    /**
     * Send a message with placeholder resolution and dynamic args.
     *
     * @param player   target player
     * @param template message template with {xxx} placeholders
     * @param context  placeholder context
     * @param args     dynamic parameters (e.g., {message})
     */
    public void sendMessage(UPlayer player, String template, PlaceholderContext context, Map<String, String> args) {
        sender.sendMessage(player, requestFor(template, context, args));
    }

    /**
     * Broadcast a message with placeholder resolution to a server.
     *
     * @param server   {@link UServer} target server
     * @param template message template with {xxx} placeholders
     * @param context  placeholder context
     */
    public void broadcastToServer(UServer server, String template, PlaceholderContext context) {
        sender.broadcastToServer(server, requestFor(template, context, null));
    }

    /**
     * Broadcast a message with placeholder resolution to all servers.
     *
     * @param template message template with {xxx} placeholders
     * @param context  placeholder context
     */
    public void broadcastToAll(String template, PlaceholderContext context) {
        sender.broadcastToAll(requestFor(template, context, null));
    }

    private static TextRenderRequest requestFor(String template, PlaceholderContext context,
                                                Map<String, String> args) {
        UPlayer audience = context == null ? null : context.getPlayer().orElse(null);
        return TextRenderRequest.of(template, audience, context, args);
    }
}

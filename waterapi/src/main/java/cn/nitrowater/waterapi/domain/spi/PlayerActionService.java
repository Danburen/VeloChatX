package cn.nitrowater.waterapi.domain.spi;

import cn.nitrowater.waterapi.domain.model.UServer;
import cn.nitrowater.waterapi.domain.shared.common.ChatFormatModel;
import cn.nitrowater.waterapi.domain.shared.common.WColor;
import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholderContext;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholderService;

import java.util.Map;

/**
 * High-level player action service with placeholder support.
 * Combines {@link PlaceholderService} and {@link ColoredMessageSender}.
 */
public class PlayerActionService {

    private final ColoredMessageSender sender;
    private final PlaceholderService placeholderService;

    /**
     * Create a new PlayerActionService.
     *
     * @param sender            the underlying platform-specific sender
     * @param placeholderService the placeholder service for template resolution
     */
    public PlayerActionService(ColoredMessageSender sender, PlaceholderService placeholderService) {
        this.sender = sender;
        this.placeholderService = placeholderService;
    }

    /**
     * Send a plain message to a player.
     *
     * @param player  target player
     * @param message plain text message
     */
    public void sendMessage(UPlayer player, String message) {
        sender.sendMessage(player, message);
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
     * Send a chat message formatted according to the configured chat format model.
     *
     * @param player  target player
     * @param model   configured chat format model
     * @param message formatted chat message
     */
    public void sendFormatted(UPlayer player, ChatFormatModel model, String message) {
        sender.sendFormatted(player, model, message);
    }

    /**
     * Broadcast a message to all players on a specific server.
     *
     * @param uServer target server
     * @param message message text
     */
    public void broadcastToServer(UServer uServer, String message) {
        sender.broadcastToServer(uServer, message);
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
        sender.broadcastToAll(message);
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
     * @param fadeIn  fade in time in ticks
     * @param stay    stay time in ticks
     * @param fadeOut fade out time in ticks
     */
    public void showTitle(UPlayer player, String main, String sub, int fadeIn, int stay, int fadeOut) {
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
        String message = placeholderService.resolve(template, context);
        sender.sendMessage(player, message);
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
        String message = placeholderService.resolve(template, context, args);
        sender.sendMessage(player, message);
    }

    /**
     * Send a colored message with placeholder resolution.
     *
     * @param player   target player
     * @param template message template with {xxx} placeholders
     * @param context  placeholder context
     * @param color    color to apply
     */
    public void sendMessage(UPlayer player, String template, PlaceholderContext context, WColor color) {
        String message = placeholderService.resolve(template, context);
        sender.sendMessage(player, message, color);
    }

    /**
     * Broadcast a message with placeholder resolution to a server.
     *
     * @param server   {@link UServer} target server
     * @param template message template with {xxx} placeholders
     * @param context  placeholder context
     */
    public void broadcastToServer(UServer server, String template, PlaceholderContext context) {
        String message = placeholderService.resolve(template, context);
        sender.broadcastToServer(server, message);
    }

    /**
     * Broadcast a message with placeholder resolution to all servers.
     *
     * @param template message template with {xxx} placeholders
     * @param context  placeholder context
     */
    public void broadcastToAll(String template, PlaceholderContext context) {
        String message = placeholderService.resolve(template, context);
        sender.broadcastToAll(message);
    }
}

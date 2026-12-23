package cn.nitrowater.waterapi.domain.infra.velocity.adapter;

import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import cn.nitrowater.waterapi.domain.model.UServer;
import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.shared.common.ChatFormatModel;
import cn.nitrowater.waterapi.domain.shared.common.WColor;
import cn.nitrowater.waterapi.domain.spi.ColoredMessageSender;
import cn.nitrowater.waterapi.utils.Colors;
import cn.nitrowater.waterapi.utils.MessageConverter;
import cn.nitrowater.waterapi.utils.MessageParser;

import java.time.Duration;
import java.util.Optional;

/**
 * Velocity implementation of {@link ColoredMessageSender}.
 * <p>
 * Uses Adventure API for message sending, title display, and sound playback.
 * Converts platform-agnostic {@link WColor} to Adventure's {@link TextColor}.
 * </p>
 * <p>
 * Two modes of operation:
 * <ul>
 *   <li><b>Auto mode</b>: Parses and preserves § color codes in the message</li>
 *   <li><b>Unified mode</b>: Strips § color codes and applies the specified WColor uniformly</li>
 * </ul>
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 */
public class VelocityColoredMessageSender implements ColoredMessageSender {

    private final ProxyServer proxyServer;

    /**
     * Create a new VelocityColoredMessageSender.
     *
     * @param proxyServer the Velocity proxy server
     */
    public VelocityColoredMessageSender(ProxyServer proxyServer) {
        this.proxyServer = proxyServer;
    }

    // === Auto mode: Parse and preserve § color codes ===

    @Override
    public void sendMessage(UPlayer player, String message) {
        toNative(player).sendMessage(MessageParser.parse(message));
    }

    @Override
    public void broadcastToServer(UServer uServer, String message) {
        getRegisteredServer(uServer.getName()).ifPresent(server ->
                server.sendMessage(MessageParser.parse(message))
        );
    }

    @Override
    public void broadcastToAll(String message) {
        Component component = MessageParser.parse(message);
        proxyServer.getAllPlayers().forEach(player -> player.sendMessage(component));
    }

    // === Unified mode: Strip § color codes and apply WColor uniformly ===

    @Override
    public void sendMessage(UPlayer player, String message, WColor color) {
        String strippedMessage = Colors.stripAllColors(message);
        Component component = Component.text(strippedMessage, toTextColor(color));
        toNative(player).sendMessage(component);
    }

    @Override
    public void broadcastToServer(String serverName, String message, WColor color) {
        getRegisteredServer(serverName).ifPresent(server -> {
            String strippedMessage = Colors.stripAllColors(message);
            Component component = Component.text(strippedMessage, toTextColor(color));
            server.sendMessage(component);
        });
    }

    @Override
    public void broadcastToAll(String message, WColor color) {
        String strippedMessage = Colors.stripAllColors(message);
        Component component = Component.text(strippedMessage, toTextColor(color));
        proxyServer.getAllPlayers().forEach(player -> player.sendMessage(component));
    }

    // === Component and other methods ===

    @Override
    public void sendFormatted(UPlayer player, ChatFormatModel model, String message) {
        if (model == ChatFormatModel.NONE) {
            sendMessage(player, message);
        } else {
            sendComponent(player, MessageConverter.convert(model, message));
        }
    }

    @Override
    public void sendComponent(UPlayer player, Object component) {
        if (component instanceof Component adventureComponent) {
            toNative(player).sendMessage(adventureComponent);
        } else {
            throw new IllegalArgumentException("Component must be a net.kyori.adventure.text.Component");
        }
    }

    @Override
    public void showTitle(UPlayer player, String main, String sub, int fadeIn, int stay, int fadeOut) {
        Component mainComponent = MessageParser.parse(main);
        Component subComponent = MessageParser.parse(sub);

        Title title = Title.title(
                mainComponent,
                subComponent,
                Title.Times.times(
                        // Config values are documented (and historically implemented) in SECONDS.
                        Duration.ofSeconds(fadeIn),
                        Duration.ofSeconds(stay),
                        Duration.ofSeconds(fadeOut)
                )
        );

        toNative(player).showTitle(title);
    }

    @Override
    public void playSound(UPlayer player, String soundKey) {
        Sound sound = Sound.sound(
                Key.key(soundKey),
                Sound.Source.MASTER,
                1.0f,
                1.0f
        );
        toNative(player).playSound(sound, Sound.Emitter.self());
    }

    // === Helper methods ===

    /**
     * Convert {@link WColor} to Adventure's {@link TextColor}.
     *
     * @param wColor the platform-agnostic color
     * @return the corresponding Adventure TextColor
     */
    private TextColor toTextColor(WColor wColor) {
        return switch (wColor) {
            case BLACK -> NamedTextColor.BLACK;
            case DARK_BLUE -> NamedTextColor.DARK_BLUE;
            case DARK_GREEN -> NamedTextColor.DARK_GREEN;
            case DARK_AQUA -> NamedTextColor.DARK_AQUA;
            case DARK_RED -> NamedTextColor.DARK_RED;
            case DARK_PURPLE -> NamedTextColor.DARK_PURPLE;
            case GOLD -> NamedTextColor.GOLD;
            case GRAY -> NamedTextColor.GRAY;
            case DARK_GRAY -> NamedTextColor.DARK_GRAY;
            case BLUE -> NamedTextColor.BLUE;
            case GREEN -> NamedTextColor.GREEN;
            case AQUA -> NamedTextColor.AQUA;
            case RED -> NamedTextColor.RED;
            case LIGHT_PURPLE -> NamedTextColor.LIGHT_PURPLE;
            case YELLOW -> NamedTextColor.YELLOW;
            case WHITE -> NamedTextColor.WHITE;
            case RESET -> NamedTextColor.WHITE;
        };
    }

    /**
     * Convert UPlayer to Velocity's native Player.
     *
     * @param player the UPlayer instance
     * @return the native Velocity Player
     */
    private Player toNative(UPlayer player) {
        return player.toNative();
    }

    /**
     * Get RegisteredServer by name from the proxy.
     *
     * @param serverName the server name
     * @return Optional containing the RegisteredServer if found
     */
    private Optional<RegisteredServer> getRegisteredServer(String serverName) {
        return proxyServer.getServer(serverName);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T toNative() {
        return (T) proxyServer;
    }
}

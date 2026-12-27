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
import cn.nitrowater.waterapi.domain.shared.common.WColor;
import cn.nitrowater.waterapi.domain.spi.ColoredMessageSender;
import cn.nitrowater.waterapi.utils.Colors;
import cn.nitrowater.waterapi.utils.render.ComponentTextRenderService;
import cn.nitrowater.waterapi.utils.render.TextRenderRequest;
import cn.nitrowater.waterapi.utils.render.TextRenderService;

import java.time.Duration;
import java.util.Optional;

/**
 * Velocity implementation of {@link ColoredMessageSender}.
 * <p>
 * Request-based sends render through the shared {@link TextRenderService}. Unified-color sends
 * strip legacy color codes and apply the given {@link WColor} uniformly.
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 */
public class VelocityColoredMessageSender implements ColoredMessageSender {

    private final ProxyServer proxyServer;
    private final TextRenderService<Component> textRenderService;

    /**
     * Create a new VelocityColoredMessageSender.
     *
     * @param proxyServer the Velocity proxy server
     */
    public VelocityColoredMessageSender(ProxyServer proxyServer) {
        this(proxyServer, new ComponentTextRenderService(null));
    }

    /**
     * Create a new VelocityColoredMessageSender backed by the shared render service.
     *
     * @param proxyServer        the Velocity proxy server
     * @param textRenderService  shared component render service
     */
    public VelocityColoredMessageSender(ProxyServer proxyServer,
                                        TextRenderService<Component> textRenderService) {
        this.proxyServer = proxyServer;
        this.textRenderService = textRenderService == null
                ? new ComponentTextRenderService(null)
                : textRenderService;
    }

    // === Auto mode: render request through the shared text render service ===

    @Override
    public void sendMessage(UPlayer player, TextRenderRequest request) {
        toNative(player).sendMessage(renderComponent(request));
    }

    @Override
    public void broadcastToServer(UServer uServer, TextRenderRequest request) {
        Component component = renderComponent(request);
        getRegisteredServer(uServer.getName()).ifPresent(server -> server.sendMessage(component));
    }

    @Override
    public void broadcastToAll(TextRenderRequest request) {
        Component component = renderComponent(request);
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
    public void sendComponent(UPlayer player, Object component) {
        if (component instanceof Component adventureComponent) {
            toNative(player).sendMessage(adventureComponent);
        } else if (component instanceof String text) {
            sendMessage(player, TextRenderRequest.of(text, player));
        } else {
            throw new IllegalArgumentException("Component must be a net.kyori.adventure.text.Component");
        }
    }

    @Override
    public void showTitle(UPlayer player, TextRenderRequest main, TextRenderRequest sub,
                          int fadeIn, int stay, int fadeOut) {
        Title title = Title.title(
                renderComponent(main),
                renderComponent(sub),
                Title.Times.times(
                        // Config values are documented (and historically implemented) in seconds.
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

    private Component renderComponent(TextRenderRequest request) {
        Component rendered = textRenderService.render(request);
        return rendered == null ? Component.empty() : rendered;
    }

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
     * @param serverName server name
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

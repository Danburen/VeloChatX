package cn.nitrowater.waterapi.domain.infra.bungeecord.adapter;

import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.model.UServer;
import cn.nitrowater.waterapi.domain.shared.common.WColor;
import cn.nitrowater.waterapi.domain.spi.ColoredMessageSender;
import cn.nitrowater.waterapi.utils.Colors;
import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.ProxyServer;
import net.md_5.bungee.api.Title;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.config.ServerInfo;
import net.md_5.bungee.api.connection.ProxiedPlayer;

/**
 * BungeeCord implementation of {@link ColoredMessageSender} using BungeeCord chat components.
 * <p>Per-entry tab-list and sound playback APIs are not exposed by BungeeCord; the
 * corresponding adapter methods degrade gracefully.</p>
 *
 * @since 2.2.2
 * @author Danburen
 */
public class BungeeColoredMessageSender implements ColoredMessageSender {

    private final ProxyServer proxyServer;

    public BungeeColoredMessageSender(ProxyServer proxyServer) {
        this.proxyServer = proxyServer;
    }

    @Override
    public void sendMessage(UPlayer player, String message) {
        toNative(player).sendMessage(TextComponent.fromLegacyText(message));
    }

    @Override
    public void broadcastToServer(UServer uServer, String message) {
        broadcastToServer(uServer.getName(), message, null);
    }

    @Override
    public void broadcastToAll(String message) {
        BaseComponent[] components = TextComponent.fromLegacyText(message);
        proxyServer.getPlayers().forEach(player -> player.sendMessage(components));
    }

    @Override
    public void sendMessage(UPlayer player, String message, WColor color) {
        toNative(player).sendMessage(coloredComponent(message, color));
    }

    @Override
    public void broadcastToServer(String serverName, String message, WColor color) {
        ServerInfo info = proxyServer.getServerInfo(serverName);
        if (info == null || info.getPlayers() == null) {
            return;
        }
        if (color == null) {
            BaseComponent[] components = TextComponent.fromLegacyText(message);
            info.getPlayers().forEach(player -> player.sendMessage(components));
        } else {
            BaseComponent component = coloredComponent(message, color);
            info.getPlayers().forEach(player -> player.sendMessage(component));
        }
    }

    @Override
    public void broadcastToAll(String message, WColor color) {
        BaseComponent component = coloredComponent(message, color);
        proxyServer.getPlayers().forEach(player -> player.sendMessage(component));
    }

    @Override
    public void sendComponent(UPlayer player, Object component) {
        if (component instanceof BaseComponent[] components) {
            toNative(player).sendMessage(components);
        } else if (component instanceof BaseComponent baseComponent) {
            toNative(player).sendMessage(baseComponent);
        } else if (component instanceof String text) {
            sendMessage(player, text);
        } else {
            throw new IllegalArgumentException("Component must be a BungeeCord BaseComponent");
        }
    }

    @Override
    public void showTitle(UPlayer player, String main, String sub, int fadeIn, int stay, int fadeOut) {
        // Config values are documented in seconds; BungeeCord Title expects ticks.
        Title title = proxyServer.createTitle()
                .title(TextComponent.fromLegacyText(main))
                .subTitle(TextComponent.fromLegacyText(sub))
                .fadeIn(fadeIn * 20)
                .stay(stay * 20)
                .fadeOut(fadeOut * 20);
        title.send(toNative(player));
    }

    @Override
    public void playSound(UPlayer player, String soundKey) {
        // BungeeCord's public API has no sound playback method; intentionally a no-op.
    }

    private TextComponent coloredComponent(String message, WColor color) {
        TextComponent component = new TextComponent(Colors.stripAllColors(message));
        component.setColor(toChatColor(color));
        return component;
    }

    private ChatColor toChatColor(WColor color) {
        return switch (color) {
            case BLACK -> ChatColor.BLACK;
            case DARK_BLUE -> ChatColor.DARK_BLUE;
            case DARK_GREEN -> ChatColor.DARK_GREEN;
            case DARK_AQUA -> ChatColor.DARK_AQUA;
            case DARK_RED -> ChatColor.DARK_RED;
            case DARK_PURPLE -> ChatColor.DARK_PURPLE;
            case GOLD -> ChatColor.GOLD;
            case GRAY -> ChatColor.GRAY;
            case DARK_GRAY -> ChatColor.DARK_GRAY;
            case BLUE -> ChatColor.BLUE;
            case GREEN -> ChatColor.GREEN;
            case AQUA -> ChatColor.AQUA;
            case RED -> ChatColor.RED;
            case LIGHT_PURPLE -> ChatColor.LIGHT_PURPLE;
            case YELLOW -> ChatColor.YELLOW;
            case WHITE -> ChatColor.WHITE;
            case RESET -> ChatColor.RESET;
        };
    }

    private ProxiedPlayer toNative(UPlayer player) {
        return player.toNative();
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T toNative() {
        return (T) proxyServer;
    }
}

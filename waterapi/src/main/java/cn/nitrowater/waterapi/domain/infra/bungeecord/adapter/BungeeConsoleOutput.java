package cn.nitrowater.waterapi.domain.infra.bungeecord.adapter;

import cn.nitrowater.waterapi.domain.spi.ConsoleOutput;
import net.md_5.bungee.api.ProxyServer;
import net.md_5.bungee.api.chat.TextComponent;

/**
 * BungeeCord implementation of {@link ConsoleOutput}.
 * <p>
 * Sends lines through the proxy console command sender instead of the plugin logger, avoiding
 * the plugin logger prefix while keeping BungeeCord's console layer responsible for formatting.
 * </p>
 *
 * @since 2.2.0
 * @author Danburen
 */
public class BungeeConsoleOutput implements ConsoleOutput {

    private final ProxyServer proxyServer;

    /**
     * Create a console output backed by the proxy console.
     *
     * @param proxyServer BungeeCord proxy server
     */
    public BungeeConsoleOutput(ProxyServer proxyServer) {
        if (proxyServer == null) {
            throw new IllegalArgumentException("proxyServer must not be null");
        }
        this.proxyServer = proxyServer;
    }

    @Override
    public void sendLine(String message) {
        proxyServer.getConsole().sendMessage(TextComponent.fromLegacyText(message));
    }
}

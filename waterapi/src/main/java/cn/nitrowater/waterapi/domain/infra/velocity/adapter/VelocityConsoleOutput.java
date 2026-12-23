package cn.nitrowater.waterapi.domain.infra.velocity.adapter;

import cn.nitrowater.waterapi.domain.spi.ConsoleOutput;
import cn.nitrowater.waterapi.utils.MessageParser;
import com.velocitypowered.api.proxy.ProxyServer;

/**
 * Velocity implementation of {@link ConsoleOutput}.
 * <p>
 * Sends lines through Velocity's console command source instead of the plugin logger, so the
 * banner does not carry the plugin logger prefix while Velocity still owns console formatting
 * and encoding.
 * </p>
 *
 * @since 2.2.0
 * @author Danburen
 */
public class VelocityConsoleOutput implements ConsoleOutput {

    private final ProxyServer proxyServer;

    /**
     * Create a console output backed by the proxy console command source.
     *
     * @param proxyServer Velocity proxy server
     */
    public VelocityConsoleOutput(ProxyServer proxyServer) {
        if (proxyServer == null) {
            throw new IllegalArgumentException("proxyServer must not be null");
        }
        this.proxyServer = proxyServer;
    }

    @Override
    public void sendLine(String message) {
        proxyServer.getConsoleCommandSource().sendMessage(MessageParser.parse(message));
    }
}

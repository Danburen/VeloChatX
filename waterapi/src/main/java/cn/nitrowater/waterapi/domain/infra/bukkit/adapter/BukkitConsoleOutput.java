package cn.nitrowater.waterapi.domain.infra.bukkit.adapter;

import cn.nitrowater.waterapi.domain.spi.ConsoleOutput;
import cn.nitrowater.waterapi.utils.Colors;
import cn.nitrowater.waterapi.utils.MessageParser;
import org.bukkit.Server;
import org.bukkit.command.CommandSender;

/**
 * Bukkit implementation of {@link ConsoleOutput}.
 * <p>
 * Sends lines through the server console sender instead of the plugin logger, so the banner does
 * not carry the plugin logger prefix.
 * </p>
 *
 * @since 2.2.2
 * @author Danburen
 */
public class BukkitConsoleOutput implements ConsoleOutput {

    private final Server server;

    /**
     * Create a console output backed by the server console sender.
     *
     * @param server Bukkit server
     */
    public BukkitConsoleOutput(Server server) {
        if (server == null) {
            throw new IllegalArgumentException("server must not be null");
        }
        this.server = server;
    }

    @Override
    public void sendLine(String message) {
        CommandSender console = server.getConsoleSender();
        if (console != null) {
            console.sendMessage(MessageParser.parse(message));
        } else {
            // Older server implementations may not expose the console sender during startup.
            server.getLogger().info(Colors.stripAllColors(message));
        }
    }
}

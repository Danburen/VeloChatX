package cn.nitrowater.waterapi.domain.spi;

/**
 * Platform console output SPI for messages that should not carry the plugin logger prefix.
 * <p>
 * Used by the startup banner, mirroring LuckPerms' console-sender approach: lines go through the
 * platform console sender/messaging API instead of the plugin logger, so the plugin name prefix
 * is not added. Platform console formatting and encoding still apply.
 * </p>
 * <p>
 * Callers should apply the shared color gate through
 * {@link cn.nitrowater.waterapi.domain.logger.LoggerService#renderForConsole(String)} before
 * passing a line to {@link #sendLine(String)}.
 * </p>
 *
 * @since 2.2.2
 * @author Danburen
 */
public interface ConsoleOutput {

    /**
     * Send one line to the platform console.
     *
     * @param message rendered line (legacy section-sign color codes are allowed; no trailing newline)
     */
    void sendLine(String message);
}

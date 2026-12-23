package cn.nitrowater.waterapi.domain.spi;

/**
 * Platform logger backend SPI.
 * <p>
 * Implementations forward already-rendered log lines to the platform-native logger
 * (SLF4J on Velocity, the platform {@code java.util.logging.Logger} on BungeeCord/Bukkit).
 * Rendering, color conversion and the ANSI gate stay in the domain
 * {@link cn.nitrowater.waterapi.domain.logger.LoggerService} implementation, so every backend
 * receives the final text to print.
 * </p>
 *
 * <p>Use {@link cn.nitrowater.waterapi.domain.logger.JulLoggerBackend} only as a fallback for
 * tests, legacy constructors or platforms without a dedicated adapter.</p>
 *
 * @since 2.2.0
 * @author Danburen
 */
public interface LoggerBackend {

    /**
     * Log an informational message.
     *
     * @param message rendered message
     */
    void info(String message);

    /**
     * Log a warning message.
     *
     * @param message rendered message
     */
    void warning(String message);

    /**
     * Log an error message.
     *
     * @param message rendered message
     */
    void error(String message);

    /**
     * Whether the platform console supports ANSI color escapes.
     *
     * @return {@code true} when ANSI escapes may be emitted
     */
    default boolean supportsAnsiColor() {
        return false;
    }
}

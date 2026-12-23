package cn.nitrowater.waterapi.domain.infra.bukkit.adapter;

import cn.nitrowater.waterapi.domain.logger.JulLoggerBackend;

import java.util.logging.Logger;

/**
 * Bukkit implementation of {@link cn.nitrowater.waterapi.domain.spi.LoggerBackend}.
 * <p>
 * Uses the plugin logger supplied by Bukkit ({@code JavaPlugin#getLogger()}).
 * </p>
 *
 * @since 2.2.2
 * @author Danburen
 */
public class BukkitLoggerBackend extends JulLoggerBackend {

    /**
     * Create a backend with default ANSI support detection.
     *
     * @param logger Bukkit plugin logger
     */
    public BukkitLoggerBackend(Logger logger) {
        super(logger);
    }

    /**
     * Create a backend with an explicit ANSI capability.
     *
     * @param logger        Bukkit plugin logger
     * @param ansiSupported whether the Bukkit console supports ANSI escapes
     */
    public BukkitLoggerBackend(Logger logger, boolean ansiSupported) {
        super(logger, ansiSupported);
    }
}

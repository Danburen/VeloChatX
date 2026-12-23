package cn.nitrowater.waterapi.domain.infra.bungeecord.adapter;

import cn.nitrowater.waterapi.domain.logger.JulLoggerBackend;

import java.util.logging.Logger;

/**
 * BungeeCord implementation of {@link cn.nitrowater.waterapi.domain.spi.LoggerBackend}.
 * <p>
 * Uses the plugin logger supplied by BungeeCord ({@code net.md_5.bungee.api.plugin.Plugin#getLogger()}),
 * so BungeeCord's console layer owns formatting, prefixes and console encoding.
 * </p>
 *
 * @since 2.2.0
 * @author Danburen
 */
public class BungeeLoggerBackend extends JulLoggerBackend {

    /**
     * Create a backend with default ANSI support detection.
     *
     * @param logger BungeeCord plugin logger
     */
    public BungeeLoggerBackend(Logger logger) {
        super(logger);
    }

    /**
     * Create a backend with an explicit ANSI capability.
     *
     * @param logger        BungeeCord plugin logger
     * @param ansiSupported whether the BungeeCord console supports ANSI escapes
     */
    public BungeeLoggerBackend(Logger logger, boolean ansiSupported) {
        super(logger, ansiSupported);
    }
}

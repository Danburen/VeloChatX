package cn.nitrowater.waterapi.domain.infra.velocity.adapter;

import cn.nitrowater.waterapi.domain.logger.AnsiSupport;
import cn.nitrowater.waterapi.domain.spi.LoggerBackend;
import org.slf4j.Logger;

/**
 * Velocity implementation of {@link LoggerBackend}.
 * <p>
 * Forwards rendered log lines to Velocity's SLF4J logger so Velocity's logging backend owns
 * formatting, prefixes, console encoding and color handling.
 * </p>
 *
 * @since 2.2.2
 * @author Danburen
 */
public class VelocityLoggerBackend implements LoggerBackend {

    private final Logger logger;
    private final boolean ansiSupported;

    /**
     * Create a backend with default ANSI support detection.
     *
     * @param logger Velocity-injected SLF4J logger
     */
    public VelocityLoggerBackend(Logger logger) {
        this(logger, AnsiSupport.isSupported());
    }

    /**
     * Create a backend with an explicit ANSI capability.
     *
     * @param logger        Velocity-injected SLF4J logger
     * @param ansiSupported whether the Velocity console supports ANSI escapes
     */
    public VelocityLoggerBackend(Logger logger, boolean ansiSupported) {
        if (logger == null) {
            throw new IllegalArgumentException("logger must not be null");
        }
        this.logger = logger;
        this.ansiSupported = ansiSupported;
    }

    @Override
    public void info(String message) {
        logger.info(message);
    }

    @Override
    public void warning(String message) {
        logger.warn(message);
    }

    @Override
    public void error(String message) {
        logger.error(message);
    }

    @Override
    public boolean supportsAnsiColor() {
        return ansiSupported;
    }
}

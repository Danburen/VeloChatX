package cn.nitrowater.waterapi.domain.logger;

import cn.nitrowater.waterapi.domain.spi.LoggerBackend;

import java.util.logging.Logger;

/**
 * Fallback {@link LoggerBackend} backed by {@link java.util.logging.Logger}.
 * <p>
 * Used by the legacy {@link JavaLoggerServiceImpl} constructors, tests and platforms without a
 * dedicated adapter. Known platforms should provide their own adapter so console prefixes,
 * encoding and color handling follow the platform logger.
 * </p>
 *
 * @since 2.2.0
 * @author Danburen
 */
public class JulLoggerBackend implements LoggerBackend {

    private final Logger logger;
    private final boolean ansiSupported;

    /**
     * Create a backend for a JUL logger looked up by name.
     *
     * @param loggerName logger name
     */
    public JulLoggerBackend(String loggerName) {
        this(Logger.getLogger(loggerName));
    }

    /**
     * Create a backend around an existing JUL logger using default ANSI detection.
     *
     * @param logger underlying logger
     */
    public JulLoggerBackend(Logger logger) {
        this(logger, AnsiSupport.isSupported());
    }

    /**
     * Create a backend around an existing JUL logger.
     *
     * @param logger        underlying logger
     * @param ansiSupported whether the console supports ANSI escapes
     */
    public JulLoggerBackend(Logger logger, boolean ansiSupported) {
        if (logger == null) {
            throw new IllegalArgumentException("logger must not be null");
        }
        this.logger = logger;
        this.ansiSupported = ansiSupported;
    }

    /**
     * Get the underlying JUL logger.
     *
     * @return the logger
     */
    public Logger getLogger() {
        return logger;
    }

    @Override
    public void info(String message) {
        logger.info(message);
    }

    @Override
    public void warning(String message) {
        logger.warning(message);
    }

    @Override
    public void error(String message) {
        logger.severe(message);
    }

    @Override
    public boolean supportsAnsiColor() {
        return ansiSupported;
    }
}

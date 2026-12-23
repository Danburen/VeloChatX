package cn.nitrowater.waterapi.domain.logger;

import cn.nitrowater.waterapi.common.AnsiColor;

import java.util.logging.Logger;

public interface LoggerService {
    /**
     * Get the underlying JUL logger when the platform backend is JUL-based.
     *
     * @deprecated platform detail; logging should go through this service and platform adapters
     *             provide the logger backend instead.
     */
    @Deprecated(since = "2.2.0", forRemoval = false)
    Logger getLogger();
    void info(String message);

    /**
     * Render a line for platform console output that bypasses the plugin logger, such as the
     * startup banner. The shared color gate applies: ANSI escapes are converted to legacy
     * section-sign colors when color parsing is enabled, and all color codes are stripped when it
     * is disabled.
     *
     * @param message raw message (may contain ANSI or section-sign color codes)
     * @return rendered line safe to pass to a platform console sender
     */
    default String renderForConsole(String message) {
        return message;
    }

    void warning(String message);

    void error(String message);

    /**
     * Log a message, if parse to ansi color mode getBoolean on, will parse chat color to ansi
     * @param message raw message
     */
    void logMessage(String message);

    /**
     * Auto log message with color, if ansi getBoolean not support will log plain message
     * Using {@link java.util.logging.Logger} to log message with {@link AnsiColor}
     * @param message message
     * @param color {@link AnsiColor} color
     */
    void autoLogMessageWithColor(String message, AnsiColor color);

    /**
     * Logging a warning message, with placeholders
     * @param template  message template that match the role of  {@link java.text.MessageFormat} given
     * @param args placements
     */
    void warning(String template, Object... args);
    void debug(String template, Object... args);
    void info(String template, Object... args);

    void debug(String message);

    /**
     * Set current debug mode
     * @param debug {@link Boolean} value
     */
    void setDebugMode(Boolean debug);

    /**
     * Set current color parse mode
     * whether console parse minecraft color to ansi and logging to terminal
     * such like <code>§c</code> -> <code>u001B[91m</code> {@link AnsiColor#RED}
     * @param messageColorParseMode value
     */
    void setMessageColorParseMode(Boolean messageColorParseMode);
}

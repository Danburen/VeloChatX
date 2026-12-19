package org.nitrowater.waterapi.domain.logger;

import org.nitrowater.waterapi.common.AnsiColor;

import java.util.logging.Logger;

public interface LoggerService {
    Logger getLogger();
    void info(String message);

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

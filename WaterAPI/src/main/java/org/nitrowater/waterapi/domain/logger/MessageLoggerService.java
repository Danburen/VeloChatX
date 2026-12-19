package org.nitrowater.waterapi.domain.logger;

import org.nitrowater.waterapi.domain.kernel.services.PluginMessageService;
import org.nitrowater.waterapi.domain.placeholder.PlaceholderService;
import org.nitrowater.waterapi.domain.shared.common.MessageTemplate;
import org.nitrowater.waterapi.domain.placeholder.PlaceholderContext;

import java.util.Map;

/**
 * Service for logging messages with template support.
 * <p>
 * All message logging should use {@link MessageTemplate} enums for type safety.
 * Custom string messages should use {@link LoggerService} directly.
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 * @see MessageTemplate
 * @see LoggerService
 */
public interface MessageLoggerService {

    /**
     * Get the underlying logger service.
     *
     * @return logger service
     */
    LoggerService getLoggerService();

    // === Template-based logging ===

    /**
     * Log an info message.
     *
     * @param template message template
     * @param args     message placeholder args
     */
    void info(MessageTemplate template, Object... args);

    /**
     * Log a warning message.
     *
     * @param template message template
     * @param args     message placeholder args
     */
    void warn(MessageTemplate template, Object... args);

    /**
     * Log an error message.
     *
     * @param template message template
     * @param args     message placeholder args
     */
    void error(MessageTemplate template, Object... args);

    /**
     * Log a success message (green colored).
     *
     * @param template message template
     * @param args     message placeholder args
     */
    void success(MessageTemplate template, Object... args);

    /**
     * Log a message with placeholder resolution.
     *
     * @param template message template with {xxx} placeholders
     * @param context  placeholder context
     */
    void info(String template, PlaceholderContext context);

    /**
     * Log a message with placeholder resolution and dynamic args.
     *
     * @param template message template
     * @param context  placeholder context
     * @param args     dynamic parameters
     */
    void info(String template, PlaceholderContext context, Map<String, String> args);

    /**
     * Log a warning message with placeholder resolution.
     *
     * @param template message template
     * @param context  placeholder context
     */
    void warn(String template, PlaceholderContext context);

    /**
     * Log an error message with placeholder resolution.
     *
     * @param template message template
     * @param context  placeholder context
     */
    void error(String template, PlaceholderContext context);

    // === Auto color logging ===

    /**
     * Log a message with automatic color conversion.
     * <p>
     * Parses Minecraft color codes (e.g., §c, §a) to ANSI colors for console output.
     * </p>
     *
     * @param template message template with {xxx} placeholders and color codes
     * @param context  placeholder context
     */
    void auto(String template, PlaceholderContext context);

    /**
     * Log a message with automatic color conversion and dynamic args.
     *
     * @param template message template with color codes
     * @param context  placeholder context
     * @param args     dynamic parameters
     */
    void auto(String template, PlaceholderContext context, Map<String, String> args);

    /**
     * Log a message with automatic color conversion
     * @param messageTemplate {@link MessageTemplate} message template
     */
    void auto(MessageTemplate messageTemplate);

    /**
     * Log a message with automatic color conversion
     *
     * @param messageTemplate {@link MessageTemplate} message template
     * @param args            parameters
     */
    void auto(MessageTemplate messageTemplate, Object... args);

    /**
     * Get plugin message service
     * @return  {@link PluginMessageService}
     */
    PluginMessageService getPluginMessageService();

    /**
     * Get placeholder service
     *
     * @return {@link PlaceholderService}
     */
    PlaceholderService getPlaceholderService();
}

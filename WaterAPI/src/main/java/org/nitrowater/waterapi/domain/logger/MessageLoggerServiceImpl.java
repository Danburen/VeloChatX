package org.nitrowater.waterapi.domain.logger;

import org.nitrowater.waterapi.domain.shared.common.MessageTemplate;
import org.nitrowater.waterapi.domain.placeholder.PlaceholderContext;
import org.nitrowater.waterapi.domain.placeholder.PlaceholderService;
import org.nitrowater.waterapi.domain.kernel.services.PluginMessageService;
import org.nitrowater.waterapi.common.AnsiColor;

import java.util.Map;

/**
 * Implementation of {@link MessageLoggerService}.
 *
 * @since 2.1.0
 * @author Danburen
 */
public class MessageLoggerServiceImpl implements MessageLoggerService {

    private final LoggerService loggerService;
    private final PluginMessageService pluginMessageService;
    private final PlaceholderService placeholderService;

    public MessageLoggerServiceImpl(LoggerService loggerService, PluginMessageService pluginMessageService, PlaceholderService placeholderService) {
        this.loggerService = loggerService;
        this.pluginMessageService = pluginMessageService;
        this.placeholderService = placeholderService;
    }

    @Override
    public LoggerService getLoggerService() {
        return loggerService;
    }

    @Override
    public void info(MessageTemplate template, Object... args) {
        loggerService.info(pluginMessageService.getPluginMessage(template.getKey(), args));
    }

    @Override
    public void warn(MessageTemplate template, Object... args) {
        // Real WARNING level: a template-based warning must not be downgraded to INFO,
        // otherwise it disappears into the normal startup noise.
        loggerService.warning(pluginMessageService.getPluginMessage(template.getKey(), args));
    }

    @Override
    public void error(MessageTemplate template, Object... args) {
        // Real SEVERE level, for the same reason as warn() above.
        loggerService.error(pluginMessageService.getPluginMessage(template.getKey(), args));
    }

    @Override
    public void success(MessageTemplate template, Object... args) {
        String message = pluginMessageService.getPluginMessage(template.getKey(), args);
        loggerService.autoLogMessageWithColor(message, AnsiColor.GREEN);
    }

    // === Placeholder-based logging ===

    @Override
    public void info(String template, PlaceholderContext context) {
        String message = placeholderService.resolve(template, context);
        loggerService.info(message);
    }

    @Override
    public void info(String template, PlaceholderContext context, Map<String, String> args) {
        String message = placeholderService.resolve(template, context, args);
        loggerService.info(message);
    }

    @Override
    public void warn(String template, PlaceholderContext context) {
        String message = placeholderService.resolve(template, context);
        loggerService.warning(message);
    }

    @Override
    public void error(String template, PlaceholderContext context) {
        String message = placeholderService.resolve(template, context);
        loggerService.error(message);
    }

    // === Auto color logging ===
    @Override
    public void auto(String template, PlaceholderContext context) {
        String message = placeholderService.resolve(template, context);
        loggerService.logMessage(message);
    }

    @Override
    public void auto(String template, PlaceholderContext context, Map<String, String> args) {
        String message = placeholderService.resolve(template, context, args);
        loggerService.logMessage(message);
    }

    @Override
    public void auto(MessageTemplate messageTemplate) {
        String message = pluginMessageService.getPluginMessage(messageTemplate);
        loggerService.logMessage(message);
    }

    @Override
    public void auto(MessageTemplate messageTemplate, Object... args) {
        String message = pluginMessageService.getPluginMessage(messageTemplate, args);
        loggerService.logMessage(message);
    }

    @Override
    public PluginMessageService getPluginMessageService() {
        return this.pluginMessageService;
    }

    @Override
    public PlaceholderService getPlaceholderService() {
        return this.placeholderService;
    }
}

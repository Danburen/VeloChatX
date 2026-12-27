package cn.nitrowater.waterapi.hock;

import cn.nitrowater.waterapi.domain.logger.LoggerService;
import cn.nitrowater.waterapi.domain.placeholder.ExternalPlaceholderResolver;

import java.util.function.Predicate;

/**
 * Optional hook for <a href="https://github.com/MiniPlaceholders/MiniPlaceholders">MiniPlaceholders</a>.
 * <p>
 * Detection is platform-neutral: callers pass a plugin-presence check and the hook only loads
 * the MiniPlaceholders API classes after the plugin is reported present. Kept separate from
 * {@link MiniPlaceholdersResolver} so the API classes are never loaded when the plugin is missing.
 * </p>
 *
 * @since 3.0.0
 */
public final class MiniPlaceholdersHook implements HockBase {

    private static final String PLUGIN_ID = "miniplaceholders";
    private static final String API_CLASS = "io.github.miniplaceholders.api.MiniPlaceholders";

    private final ExternalPlaceholderResolver resolver;

    private MiniPlaceholdersHook(ExternalPlaceholderResolver resolver) {
        this.resolver = resolver;
    }

    /**
     * Detect MiniPlaceholders and create its hook when installed.
     *
     * @param pluginPresence platform check for whether a plugin id is installed
     * @param loggerService  logger for detection diagnostics, may be {@code null}
     * @return hook, or {@code null} when MiniPlaceholders or its API is unavailable
     */
    public static MiniPlaceholdersHook createIfAvailable(
            Predicate<String> pluginPresence, LoggerService loggerService) {
        boolean installed = pluginPresence != null && pluginPresence.test(PLUGIN_ID);
        if (!installed) {
            if (loggerService != null) {
                loggerService.debug("MiniPlaceholders not detected; optional placeholder integration disabled.");
            }
            return null;
        }
        try {
            Class.forName(API_CLASS, false, MiniPlaceholdersHook.class.getClassLoader());
            MiniPlaceholdersHook hook = new MiniPlaceholdersHook(new MiniPlaceholdersResolver());
            if (loggerService != null) {
                loggerService.debug("MiniPlaceholders detected; placeholder integration enabled.");
            }
            return hook;
        } catch (Throwable error) {
            if (loggerService != null) {
                loggerService.warning("MiniPlaceholders plugin found but its API is unavailable: " + error.getMessage());
            }
            return null;
        }
    }

    /**
     * Return the placeholder resolver backed by MiniPlaceholders.
     *
     * @return placeholder resolver
     */
    public ExternalPlaceholderResolver getResolver() {
        return resolver;
    }

    /**
     * MiniPlaceholders exposes only static API methods, so the hook's API handle is the resolver
     * that bridges those placeholders into the rendering pipeline.
     *
     * @return placeholder resolver
     */
    @Override
    public Object getAPI() {
        return resolver;
    }
}

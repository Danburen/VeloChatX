package org.nitrowater.waterapi.domain.placeholder;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Placeholder service interface.
 * Provides placeholder resolution capability for plugins.
 */
public interface PlaceholderService {

    /**
     * Resolve placeholders in template string.
     * <p>
     * Uses lazy resolution: only resolves placeholders that actually appear
     * in the template, avoiding unnecessary data fetching. For example, if
     * the template is "{player} joined" and you have registered resolvers
     * for {player}, {prefix}, {group}, only the {player} resolver will be
     * called.
     * </p>
     *
     * @param template  template string with {xxx} placeholders
     * @param context   placeholder context
     * @see #resolve(String, PlaceholderContext, Map)
     * @return resolved string
     */
    String resolve(String template, PlaceholderContext context);

    /**
     * Resolve placeholders with dynamic parameters.
     * <p>
     * Uses lazy resolution: only resolves placeholders that actually appear
     * in the template. Dynamic args are checked first, then static resolvers
     * are called only for placeholders not found in args. For example:
     * <pre>{@code
     * Template: "{player} said {message}"
     * Args: {"message": "Hello"}
     * Only {message} is resolved from args, {player} is resolved from resolvers
     * }</pre>
     * </p>
     *
     * @param template  template string
     * @param context   placeholder context
     * @param args      dynamic parameters (e.g., {message})
     * @return resolved string
     */
    String resolve(String template, PlaceholderContext context, Map<String, String> args);

    /**
     * Register a custom placeholder resolver.
     *
     * @param key       placeholder key (without braces)
     * @param resolver  resolver function
     */
    void register(String key, PlaceholderResolver resolver);

    /**
     * Register a dynamic placeholder resolver.
     * Used for placeholders with variable keys (e.g., {lobby_channel_online}).
     *
     * @param pattern   pattern identifier
     * @param resolver  resolver function
     */
    void registerDynamic(String pattern, DynamicPlaceholderResolver resolver);

    /**
     * Unregister a placeholder.
     *
     * @param key  placeholder key
     */
    void unregister(String key);

    /**
     * Register a contributor and contribute its placeholders.
     *
     * @param contributor  the contributor
     */
    void registerContributor(PlaceholdersContributor contributor);

    /**
     * Register several contributors at once.
     *
     * @param contributors the contributors (ignored when {@code null})
     */
    void registerContributors(PlaceholdersContributor... contributors);

    /**
     * Contribute all placeholders from all registered contributors.
     */
    void contributeAll();

    /**
     * Get registered keys
     * @return  {@link List} of registered keys
     */
    List<String> getRegisteredKeys();
}

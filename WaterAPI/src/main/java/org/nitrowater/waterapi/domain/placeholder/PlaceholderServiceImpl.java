package org.nitrowater.waterapi.domain.placeholder;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Implementation of {@link PlaceholderService}.
 * <p>
 * Supports lazy placeholder resolution: only resolves placeholders that
 * actually appear in the template, avoiding unnecessary data fetching.
 * </p>
 * <p>
 * Placeholder keys are matched case-insensitively ({@code {Player}} and
 * {@code {player}} both work), while literal text in the template keeps its
 * original casing.
 * </p>
 */
public class PlaceholderServiceImpl implements PlaceholderService {

    private static final Pattern PERCENT_PATTERN = Pattern.compile("%([^%]+)%");
    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{([^}]+)\\}");

    private final Map<String, PlaceholderResolver> resolvers = new HashMap<>();
    private final List<DynamicPlaceholderEntry> dynamicEntries = new ArrayList<>();
    private final List<PlaceholdersContributor> contributors = new ArrayList<>();

    @Override
    public String resolve(String template, PlaceholderContext context) {
        return resolve(template, context, null);
    }

    @Override
    public String resolve(String template, PlaceholderContext context, Map<String, String> args) {
        if (template == null || template.isEmpty()) return template;
        // Convert %xxx% to {xxx} without touching the casing of literal text.
        String result = PERCENT_PATTERN.matcher(template).replaceAll("{$1}");
        Set<String> requiredPlaceholders = extractPlaceholders(result);
        // Apply dynamic values (only for required placeholders). Values carried by the context
        // (e.g. the chat message of a log line) are applied too; explicit call args win.
        for (Map.Entry<String, String> entry : dynamicValues(context, args).entrySet()) {
            if (requiredPlaceholders.contains(entry.getKey().toLowerCase(Locale.ROOT))) {
                result = replacePlaceholder(result, entry.getKey(), entry.getValue());
            }
        }
        // Apply static resolvers (only for required placeholders)
        for (String key : requiredPlaceholders) {
            PlaceholderResolver resolver = resolvers.get(key);
            if (resolver != null) {
                result = replacePlaceholder(result, key, resolver.resolve(context));
            }
        }
        // Apply dynamic (pattern based) resolvers, e.g. "{login_channel_online}"
        for (DynamicPlaceholderEntry entry : dynamicEntries) {
            result = applyDynamic(result, entry, context);
        }
        return result;
    }

    /**
     * Merge the context's dynamic params with the per-call args. Explicit args take precedence
     * over the context params when both define the same key.
     */
    private static Map<String, String> dynamicValues(PlaceholderContext context, Map<String, String> args) {
        Map<String, String> contextParams = context == null ? null : context.getDynamicParams();
        if (contextParams == null || contextParams.isEmpty()) {
            return args == null ? Map.of() : args;
        }
        if (args == null || args.isEmpty()) {
            return contextParams;
        }
        Map<String, String> merged = new HashMap<>(contextParams);
        merged.putAll(args);
        return merged;
    }

    /**
     * Resolve every placeholder whose name contains the entry's pattern.
     * The resolver receives the full placeholder name (without braces).
     */
    private String applyDynamic(String text, DynamicPlaceholderEntry entry, PlaceholderContext context) {
        Pattern pattern = Pattern.compile(
                "\\{([^}]*" + Pattern.quote(entry.getPattern()) + "[^}]*)\\}",
                Pattern.CASE_INSENSITIVE
        );
        Matcher matcher = pattern.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            // Placeholder names are matched case-insensitively; pass the canonical lower-case
            // name to the resolver so pattern-based logic (e.g. "_channel_online") is stable.
            String fullKey = matcher.group(1).toLowerCase(java.util.Locale.ROOT);
            String value = entry.getResolver().resolve(fullKey, context);
            matcher.appendReplacement(sb, Matcher.quoteReplacement(value == null ? "" : value));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    /**
     * Replace {@code {key}} case-insensitively, preserving literal text casing.
     */
    private static String replacePlaceholder(String text, String key, String value) {
        return Pattern.compile("\\{" + Pattern.quote(key) + "\\}", Pattern.CASE_INSENSITIVE)
                .matcher(text)
                .replaceAll(Matcher.quoteReplacement(value == null ? "" : value));
    }

    /**
     * Extract all placeholder keys from the template (lower-cased).
     * For example, from "Hello {player}, welcome to {server}!"
     * it extracts {"player", "server"}.
     *
     * @param template the template string
     * @return set of placeholder keys (without braces, lower-cased)
     */
    private Set<String> extractPlaceholders(String template) {
        Set<String> placeholders = new HashSet<>();
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(template);
        while (matcher.find()) {
            placeholders.add(matcher.group(1).toLowerCase());
        }
        return placeholders;
    }

    @Override
    public void register(String key, PlaceholderResolver resolver) {
        resolvers.put(key.toLowerCase(), resolver);
    }

    @Override
    public void registerDynamic(String pattern, DynamicPlaceholderResolver resolver) {
        dynamicEntries.add(new DynamicPlaceholderEntry(pattern, resolver));
    }

    @Override
    public void unregister(String key) {
        resolvers.remove(key.toLowerCase());
    }

    @Override
    public void registerContributor(PlaceholdersContributor contributor) {
        contributors.add(contributor);
        contributor.contributePlaceholders(this);
    }

    @Override
    public void registerContributors(PlaceholdersContributor... contributors) {
        if(contributors != null && contributors.length > 0) {
            for (PlaceholdersContributor contributor : contributors) {
                this.contributors.add(contributor);
                contributor.contributePlaceholders(this);
            }
        }
    }

    @Override
    public void contributeAll() {
        resolvers.clear();
        dynamicEntries.clear();
        for (PlaceholdersContributor contributor : contributors) {
            contributor.contributePlaceholders(this);
        }
    }

    @Override
    public List<String> getRegisteredKeys() {
        List<String> keys = new ArrayList<>(resolvers.keySet());
        for (DynamicPlaceholderEntry entry : dynamicEntries) {
            keys.add("*_" + entry.getPattern());
        }
        return keys;
    }
}

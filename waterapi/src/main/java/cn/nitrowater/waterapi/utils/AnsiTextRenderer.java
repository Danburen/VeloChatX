package cn.nitrowater.waterapi.utils;

import cn.nitrowater.waterapi.common.AnsiColor;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Simple text renderer for file-based templates.
 * <p>Supports Spring Boot-style placeholders like {@code ${AnsiColor.BRIGHT_GREEN}} and
 * business placeholders provided by callers (for example {@code ${plugin.name}}).</p>
 *
 * @since 2.2.2
 */
public final class AnsiTextRenderer {
    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\$\\{([^}]+)}");

    private AnsiTextRenderer() {
    }

    /**
     * Render placeholders in a template.
     *
     * @param template template text
     * @param values   custom placeholder values (keys may be {@code plugin.name} or {@code ${plugin.name}})
     * @return rendered text
     */
    public static String render(String template, Map<String, String> values) {
        if (template == null || template.isEmpty() || template.indexOf("${") < 0) {
            return template;
        }
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(template);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            String key = matcher.group(1).trim();
            String replacement = resolve(key, values);
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement != null ? replacement : matcher.group(0)));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private static String resolve(String key, Map<String, String> values) {
        if (values != null) {
            String direct = values.get(key);
            if (direct != null) {
                return direct;
            }
            String wrapped = values.get("${" + key + "}");
            if (wrapped != null) {
                return wrapped;
            }
        }
        return resolveAnsiColor(key);
    }

    private static String resolveAnsiColor(String key) {
        String normalized = key.trim();
        if (normalized.startsWith("AnsiColor.")) {
            normalized = normalized.substring("AnsiColor.".length());
        } else if (normalized.startsWith("AnsiStyle.")) {
            normalized = normalized.substring("AnsiStyle.".length());
        } else if (normalized.startsWith("AnsiBackground.")) {
            // Background colors are not modeled yet; keep placeholder unchanged.
            return null;
        } else if (normalized.contains(".")) {
            return null;
        } else {
            // Bare keys are treated as non-color placeholders.
            return null;
        }

        normalized = normalized.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        if ("DEFAULT".equals(normalized)) {
            return AnsiColor.DEFAULT.code();
        }
        try {
            AnsiColor color = AnsiColor.valueOf(normalized);
            String code = color.code();
            return code != null ? code : "";
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}

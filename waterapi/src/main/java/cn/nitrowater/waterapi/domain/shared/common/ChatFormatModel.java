package cn.nitrowater.waterapi.domain.shared.common;

import java.util.Locale;

public enum ChatFormatModel {
    NONE,
    LEGACY,
    MINI_MESSAGE;

    /**
     * Parse the configured format-model value, accepting the documented aliases.
     *
     * @param raw configured value, may be {@code null}
     * @return parsed model, never {@code null}
     */
    public static ChatFormatModel fromConfig(String raw) {
        if (raw == null) {
            return NONE;
        }
        return switch (raw.toLowerCase(Locale.ROOT)) {
            case "legacy" -> LEGACY;
            case "mini-message", "minimessage", "mini_message" -> MINI_MESSAGE;
            default -> NONE;
        };
    }
}

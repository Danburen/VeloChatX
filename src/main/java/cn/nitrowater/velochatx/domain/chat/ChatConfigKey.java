package cn.nitrowater.velochatx.domain.chat;

import cn.nitrowater.waterapi.domain.shared.config.ConfigKey;

/**
 * Configuration keys for chat settings.
 * <p>
 * These keys correspond to entries in {@code config.yml} under the
 * chat and ban-words sections.
 * </p>
 *
 * @author Danburen
 * @since 2.1.0
 */
public enum ChatConfigKey implements ConfigKey {
    /**
     * Whether crossing (cross-server) chat is enabled
     */
    CROSSING_CHAT_ENABLED("crossing-chat-enable", true),
    /**
     * Chat format template
     */
    CHAT_FORMAT("chat-format", "{channel}{Group}{Server}{Prefix}{Player}{Suffix} §8:§r {Message}"),
    /**
     * Chat format model: none, legacy, mini-message
     */
    CHAT_FORMAT_MODEL("chat-format-model", "none"),

    // Ban words
    /**
     * Whether ban words filter is enabled
     */
    BAN_WORDS_ENABLED("ban-words.enable", false),
    /**
     * Whether to log ban word detection to console
     */
    BAN_WORDS_LOG("ban-words.log-to-console", false),
    /**
     * Comma-separated list of banned words
     */
    BAN_WORDS_LIST("ban-words.words", ""),
    LOG_CHAT_ENABLED("log-text.enable", true),
    LOG_CHAT_CONVERT("log-text.convert", true),

    // Mention title
    /**
     * Whether to show a title on the mentioned player's screen
     */
    MENTION_SHOW_TITLE_ENABLED("mention-show-title.enable", false),
    /**
     * Mention title fade-in time (seconds)
     */
    MENTION_TITLE_FADE_IN("mention-show-title.time.fade-in", 10),
    /**
     * Mention title stay time (seconds)
     */
    MENTION_TITLE_STAY("mention-show-title.time.stay", 40),
    /**
     * Mention title fade-out time (seconds)
     */
    MENTION_TITLE_FADE_OUT("mention-show-title.time.fade-out", 10);

    private final String key;
    private final Object defaultValue;

    ChatConfigKey(String key, Object defaultValue) {
        this.key = key;
        this.defaultValue = defaultValue;
    }

    @Override
    public String getKey() {
        return key;
    }

    @Override
    public Object getDefaultValue() {
        return defaultValue;
    }
}

package cn.nitrowater.velochatx.domain.shared;

import cn.nitrowater.waterapi.domain.shared.common.MessageTemplate;

/**
 * VeloChatX system messages, loaded from system-message/*.yml.
 * <p>
 * These messages are built-in and not recommended for user customization.
 * </p>
 *
 * @author Danburen
 * @since 2.1.0
 */
public enum VeloChatXSystemMessage implements MessageTemplate {
    // First launch
    FIRST_LAUNCH_TITLE("first-launch-title"),
    FIRST_LAUNCH_DOCS("first-launch-docs"),
    // Channel info
    SHOW_CHANNEL_INFO_COMMAND_TITLE("show-channel-info-command-title"),
    SHOW_CHANNEL_INFO_COMMAND_ENTRY("show-channel-info-command-entry"),
    // Status command
    STATUS_COMMAND_TITLE("status-command-title"),
    STATUS_SERVER_LINE("status-server-line"),
    STATUS_CHANNEL_LINE("status-channel-line"),
    STATUS_BROADCAST_LINE("status-broadcast-line"),
    // Log format
    BAN_WORDS_LOG("ban-words-log-message"),
    // Internal hints
    FAIL_PARSING_CHAT_FORMAT("fail-parsing-chat-format-message"),
    // Command help text
    MENTION_COMMAND_FORMAT("mention-command-format-message"),
    MSG_COMMAND_FORMAT("msg-command-format-message"),
    CONFIG_COMMAND_FORMAT("config-command-format-message"),
    HELP_COMMAND_FORMAT("help-command-format-message"),
    ON_COMMAND_FORMAT("on-command-format-message"),
    OFF_COMMAND_FORMAT("off-command-format-message"),
    CONTROL_COMMAND_FORMAT("control-command-format-message"),
    SHOW_CHANNEL_INFO_COMMAND_FORMAT("show-channel-info-command-format-message"),
    LIST_COMMAND_FORMAT("list-command-format-message"),
    ME_COMMAND_FORMAT("me-command-format-message"),
    ME_CHAT_LINE("me-chat-line"),
    ME_CHAT_ENABLED_VALUE("me-chat-enabled-value"),
    ME_CHAT_DISABLED_VALUE("me-chat-disabled-value"),
    ME_BAN_LINE("me-ban-line"),
    ME_BAN_NONE_VALUE("me-ban-none-value"),
    ME_BAN_TEMPORARY_VALUE("me-ban-temporary-value"),
    ME_BAN_PERMANENT_VALUE("me-ban-permanent-value"),
    ME_BLOCKED_LINE("me-blocked-line"),
    ME_BLOCKED_NONE_VALUE("me-blocked-none-value"),
    ME_BLOCKED_LIST_VALUE("me-blocked-list-value"),
    PLACEHOLDER_COMMAND_FORMAT("placeholder-command-format-message"),
    RELOAD_COMMAND_FORMAT("reload-command-format-message"),
    STATUS_COMMAND_FORMAT("status-command-format-message"),
    ANNOUNCE_COMMAND_FORMAT("announce-command-format-message"),
    ANNOUNCE_SUCCESS("announce-success-message"),
    ANNOUNCE_UNKNOWN_SERVER("announce-unknown-server-message"),
    ANNOUNCE_UNKNOWN_CHANNEL("announce-unknown-channel-message"),
    ANNOUNCE_FAILURE("announce-failure-message"),
    BAN_COMMAND_FORMAT("ban-command-format-message"),
    BAN_LIST_COMMAND_FORMAT("ban-list-command-format-message"),
    BAN_LIST_TITLE("ban-list-title-message"),
    BAN_LIST_ENTRY("ban-list-entry-message"),
    BAN_LIST_EMPTY("ban-list-empty-message"),
    BAN_SUCCESS("ban-success-message"),
    BAN_EXTENDED_SUCCESS("ban-extended-success-message"),
    BAN_PERMANENT_SUCCESS("ban-permanent-success-message"),
    BAN_INVALID_DURATION("ban-invalid-duration-message"),
    UNBAN_COMMAND_FORMAT("unban-command-format-message"),
    UNBAN_SUCCESS("unban-success-message"),
    UNBAN_NOT_BANNED("unban-not-banned-message"),
    MIGRATE_COMMAND_FORMAT("migrate-command-format-message"),
    // Server/channel binding diagnostics (see BindingDiagnostics)
    BINDING_UNBOUND_SERVER("binding-unbound-server"),
    BINDING_PHANTOM_SERVER("binding-phantom-server"),
    BINDING_CHANNEL_UNKNOWN_SERVER("binding-channel-unknown-server"),
    BINDING_CHANNEL_EMPTY("binding-channel-empty"),
    BINDING_CHANNEL_EMPTY_DROPPED("binding-channel-empty-dropped"),
    BINDING_SERVER_WITHOUT_CHANNEL("binding-server-without-channel"),
    BINDING_CHECK_OK("binding-check-ok"),
    BINDING_SUMMARY_WARNING("binding-summary-warning"),
    BINDING_SUMMARY_INFO("binding-summary-info"),
    BINDING_LEGACY_HINT("binding-legacy-hint"),
    STATUS_BINDING_TITLE("status-binding-title"),
    STATUS_BINDING_ENTRY("status-binding-entry"),
    STATUS_BINDING_ISSUES("status-binding-issues"),
    // Remote monitoring (/velochatx remote)
    REMOTE_COMMAND_FORMAT("remote-command-format-message"),
    REMOTE_STATUS_TITLE("remote-status-title"),
    REMOTE_STATUS_LINE("remote-status-line"),
    REMOTE_STATUS_DETAIL_LINE("remote-status-detail-line"),
    REMOTE_SET_SUCCESS("remote-set-success"),
    REMOTE_SET_FAILURE("remote-set-failure"),
    REMOTE_CONNECTED("remote-connected"),
    REMOTE_DISCONNECTED("remote-disconnected"),
    REMOTE_DISABLED("remote-disabled"),
    REMOTE_KEY_HINT("remote-key-hint"),
    REMOTE_SITE_DISABLED("remote-site-disabled");

    private final String key;

    VeloChatXSystemMessage(String key) {
        this.key = key;
    }

    @Override
    public String getKey() {
        return key;
    }
}

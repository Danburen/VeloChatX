package cn.nitrowater.velochatx.domain.chat;

import cn.nitrowater.velochatx.domain.shared.Initializable;
import cn.nitrowater.velochatx.domain.shared.VeloChatXSystemMessage;
import cn.nitrowater.waterapi.domain.kernel.application.KernelConfigUpdateEvent;
import cn.nitrowater.waterapi.domain.logger.MessageLoggerService;
import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.model.UServer;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholderContext;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholderService;
import cn.nitrowater.waterapi.domain.shared.common.ChatFormatModel;
import cn.nitrowater.waterapi.domain.shared.config.Config;
import cn.nitrowater.waterapi.utils.StringUtil;
import cn.nitrowater.waterapi.utils.render.TextRenderRequest;
import cn.nitrowater.waterapi.utils.render.TextRenderService;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Implementation of {@link ChatService}.
 * <p>
 * This service handles chat formatting and ban words filtering.
 * </p>
 *
 * @author Danburen
 * @since 2.1.0
 */
public class ChatServiceImpl implements ChatService, Initializable {

    private final PlaceholderService placeholderService;
    private final MessageLoggerService messageLoggerService;
    private final TextRenderService<?> textRenderService;
    private volatile Config config;
    // Volatile: written on config-reload threads, read on chat event threads.
    private volatile String chatFormat = "{server}{player}: {message}";

    /**
     * Create a new ChatServiceImpl.
     *
     * @param config             the config to read from
     * @param placeholderService the placeholder service for template resolution
     */
    public ChatServiceImpl(Config config, PlaceholderService placeholderService, MessageLoggerService messageLoggerService) {
        this(config, placeholderService, messageLoggerService, TextRenderService.legacy());
    }

    /**
     * Create a new ChatServiceImpl sharing the platform text render service.
     *
     * @param config               the config to read from
     * @param placeholderService   the placeholder service for template resolution
     * @param messageLoggerService message logger for chat warnings
     * @param textRenderService    shared platform service whose format model is refreshed here
     */
    public ChatServiceImpl(Config config, PlaceholderService placeholderService,
                           MessageLoggerService messageLoggerService, TextRenderService<?> textRenderService) {
        this.config = config;
        this.placeholderService = placeholderService;
        this.messageLoggerService = messageLoggerService;
        this.textRenderService = textRenderService == null ? TextRenderService.legacy() : textRenderService;
    }

    /**
     * Read the chat format and apply the configured log color mode.
     */
    @Override
    public void init() {
        refreshChatFormat();
        applyLogColorMode();
    }

    @Override
    public Config getConfig() {
        return config;
    }

    @Override
    public void onEvent(KernelConfigUpdateEvent event) {
        this.config = event.getConfig();
        refreshChatFormat();
        applyLogColorMode();
    }

    /**
     * Re-read {@code chat-format} from config, falling back to the default when the
     * required placeholders are missing. Called on construction and on every config
     * reload so format changes apply without a restart.
     */
    private void refreshChatFormat() {
        String format = getConfig().get(ChatConfigKey.CHAT_FORMAT, "{server} {player}: {message}");
        // Placeholder keys are case-insensitive ({Server}/{server}), so compare in lower case.
        String lowerFormat = format.toLowerCase(Locale.ROOT);
        if (!(lowerFormat.contains("{server}") && lowerFormat.contains("{player}") && lowerFormat.contains("{message}"))) {
            format = "{server} {player}: {message}";
            messageLoggerService.warn(VeloChatXSystemMessage.FAIL_PARSING_CHAT_FORMAT);
        }
        this.chatFormat = format;
        this.textRenderService.setModel(getChatFormatModel());
    }

    /**
     * Push {@code log-text.convert} into the shared logger.
     * <p>That switch decides how <b>all</b> console/log output renders Minecraft color codes:
     * {@code true} converts {@code §} codes to ANSI terminal colors (the log file stays clean
     * because Velocity strips ANSI there), {@code false} strips them so raw {@code §} codes are
     * never printed. Re-applied on every config reload.</p>
     */
    private void applyLogColorMode() {
        messageLoggerService.getLoggerService()
                .setMessageColorParseMode(getConfig().getBoolean(ChatConfigKey.LOG_CHAT_CONVERT));
    }

    @Override
    public String formatMessage(String message, UPlayer player) {
        return formatMessage(chatFormat, message, player);
    }

    @Override
    public ChatFormatModel getChatFormatModel() {
        String raw = getConfig().get(ChatConfigKey.CHAT_FORMAT_MODEL, "none");
        return ChatFormatModel.fromConfig(raw);
    }

    @Override
    public String formatMessage(String template, String message, UPlayer player) {
        return placeholderService.resolve(template, buildContext(player), argsOf(message));
    }

    @Override
    public TextRenderRequest buildRenderRequest(String message, UPlayer player) {
        return TextRenderRequest.of(
                chatFormat,
                player,
                buildContext(player),
                argsOf(message),
                getChatFormatModel());
    }

    private static PlaceholderContext buildContext(UPlayer player) {
        String serverName = player.getCurrentServer()
                .map(UServer::getName)
                .orElse("unknown");
        return PlaceholderContext.builder()
                .player(player)
                .serverName(serverName)
                .build();
    }

    private static Map<String, String> argsOf(String message) {
        Map<String, String> args = new HashMap<>();
        args.put("message", message);
        return args;
    }

    @Override
    public boolean hasBannedWords(String message) {
        if (!getConfig().getBoolean(ChatConfigKey.BAN_WORDS_ENABLED)) {
            return false;
        }

        String banWords = getConfig().get(ChatConfigKey.BAN_WORDS_LIST);
        if (StringUtil.isBlank(banWords)) {
            return false;
        }

// Case-insensitive, trimmed entries drop blanks so " spam" matches and ",," never matches all.
        String lowerMessage = message.toLowerCase(Locale.ROOT);
        for (String bannedWord : banWords.split(",")) {
            String word = bannedWord.trim().toLowerCase(Locale.ROOT);
            if (!word.isEmpty() && lowerMessage.contains(word)) {
                return true;
            }
        }
        return false;
    }
}

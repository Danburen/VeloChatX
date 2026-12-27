package cn.nitrowater.velochatx.domain.chat;

import cn.nitrowater.waterapi.domain.kernel.application.KernelConfigUpdateEvent;
import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.shared.common.ChatFormatModel;
import cn.nitrowater.waterapi.domain.shared.service.ConfigurableService;
import cn.nitrowater.waterapi.domain.shared.service.EventListener;
import cn.nitrowater.waterapi.utils.render.TextRenderRequest;

/**
 * Service interface for chat functionality.
 * <p>
 * Handles chat formatting, crossing chat, and ban words filtering.
 * </p>
 *
 * @author Danburen
 * @see ChatConfigKey
 * @since 2.1.0
 */
public interface ChatService extends ConfigurableService<ChatConfigKey>,
        EventListener<KernelConfigUpdateEvent> {

    /**
     * Format a chat message with player and server placeholders.
     * <p>
     * Resolves placeholders like {player}, {server}, {channel} from context,
     * then replaces {message} with the actual chat message.
     * </p>
     *
     * @param message the raw chat message
     * @param player  the player who sent the message
     * @return the formatted message
     */
    String formatMessage(String message, UPlayer player);

    /**
     * Format a chat message with a custom template.
     *
     * @param template the format template (e.g., "{server} {player}: {message}")
     * @param message  the raw chat message
     * @param player   the player who sent the message
     * @return the formatted message
     */
    String formatMessage(String template, String message, UPlayer player);

    /**
     * Build a render request for a chat message so placeholder resolution and format-model
     * parsing happen together in the platform {@code TextRenderService}.
     *
     * @param message the raw chat message
     * @param player  the player who sent the message
     * @return render request carrying the chat template, sender context and message argument
     */
    TextRenderRequest buildRenderRequest(String message, UPlayer player);

    /**
     * Get the configured chat format model.
     *
     * @return the chat format model (never null, defaults to {@link ChatFormatModel#NONE})
     */
    ChatFormatModel getChatFormatModel();

    /**
     * Check if a message contains any banned words.
     *
     * @param message the message to check
     * @return {@code true} if the message contains banned words
     */
    boolean hasBannedWords(String message);
}

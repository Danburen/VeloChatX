package org.nitrowater.waterapi.domain.message;

import org.nitrowater.waterapi.domain.config.application.ConfigService;
import org.nitrowater.waterapi.domain.shared.common.MessageTemplate;

public interface MessageService extends ConfigService {
    /**
     * Get the message from config file or properties.
     * @param key the key of the message.
     */
    String getMessage(String key);
    /**
     * Get the message from config file or properties.
     * default from resource files of jar package.
     * <p>lazy loadFile message from path, if file in plugin path not found,
     * will try to loadFile default messages from resources</p>
     *
     * @param key  the key of the message.
     * @param lang the language of the message.
     * @return the message from config file or properties.<code>"MISSING_MESSAGE"</code>
     * will be return if key getBoolean missing.
     */
    String getMessage(String key, String lang);

    boolean isLangExist(String lang);

    /**
     * Get a message by MessageTemplate.
     * Automatically determines the message source based on the template type:
     * - Custom messages → message/*.yml
     * - System messages → system-message/*.yml
     *
     * @param template the message template enum
     * @param lang     the language of the message
     * @return the message, or a missing message placeholder if not found
     */
    String getMessage(MessageTemplate template, String lang);

    /**
     * Get a system message by key (from system-message/*.yml).
     * System messages are built-in and not recommended for user customization.
     *
     * @param key the key of the system message.
     * @return the system message, or a missing message placeholder if not found.
     */
    String getSystemMessage(String key);

    /**
     * Get a system message by key and language.
     *
     * @param key  the key of the system message.
     * @param lang the language of the message.
     * @return the system message, or a missing message placeholder if not found.
     */
    String getSystemMessage(String key, String lang);

}

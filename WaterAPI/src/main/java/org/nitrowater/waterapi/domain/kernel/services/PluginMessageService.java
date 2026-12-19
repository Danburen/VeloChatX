package org.nitrowater.waterapi.domain.kernel.services;

import org.nitrowater.waterapi.domain.config.application.Reloadable;
import org.nitrowater.waterapi.domain.shared.common.MessageTemplate;

import java.io.IOException;

public interface PluginMessageService extends Reloadable {

    /**
     * Get a plugin message by key
     * @param key   {@link String} message key
     * @return      {@link String} message value
     */
    String getPluginMessage(String key);

    /**
     * Get a plugin message by key and place messages with {@link java.text.MessageFormat}
     * @param key   message key
     * @param args  placeholders arguments
     * @return  parsed message
     */
    String getPluginMessage(String key, Object... args);

    /**
     * Load local plugin messages
     * @param lang  lang to load
     * @throws IOException  if the locale file not found
     */
    void loadLocale(String lang) throws IOException;

    /**
     * Get plugin message
     * @param templateKey     {@link MessageTemplate} message template key
     * @return  message
     */
    String getPluginMessage(MessageTemplate templateKey);

    /***
     * Get a plugin message by template with parameters plased
     * @param messageTemplate   {@link MessageTemplate} message template
     * @param args              placeholders arguments
     * @return                  {@link String} parsed message
     */
    String getPluginMessage(MessageTemplate messageTemplate, Object... args);
}

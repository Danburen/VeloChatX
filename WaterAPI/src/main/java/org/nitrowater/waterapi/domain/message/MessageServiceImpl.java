package org.nitrowater.waterapi.domain.message;

import org.nitrowater.waterapi.domain.config.application.SourceType;
import org.nitrowater.waterapi.domain.shared.config.ConfigData;
import org.nitrowater.waterapi.domain.shared.common.BatchActionResult;
import org.nitrowater.waterapi.domain.shared.common.Constants;
import org.nitrowater.waterapi.domain.shared.common.MessageTemplate;
import org.nitrowater.waterapi.domain.kernel.ConfigLoader;
import org.nitrowater.waterapi.domain.kernel.KernelEventHandler;
import org.nitrowater.waterapi.domain.kernel.LocaleConfig;
import org.nitrowater.waterapi.domain.logger.LoggerService;
import org.nitrowater.waterapi.utils.PathUtil;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class MessageServiceImpl implements MessageService {
    /// Key: lang, value: {@link ConfigData}
    private final Map<String, ConfigData> messages = new HashMap<>();
    /// Key: lang, value: {@link ConfigData} for system messages
    private final Map<String, ConfigData> systemMessages = new HashMap<>();
    private final LoggerService loggerService;
    private final LocaleConfig localeConfig;
    private final ConfigLoader configLoader;
    private final String CONFIG_BASE_NAME_MESSAGES = Constants.MESSAGE;
    private final String CONFIG_BASE_NAME_SYSTEM_MESSAGES = "system-message";

    public MessageServiceImpl(LoggerService loggerService, LocaleConfig localeConfig,
                              ConfigLoader configLoader, KernelEventHandler exceptionHandler) {
        this.loggerService = loggerService;
        this.localeConfig = localeConfig;
        this.configLoader = configLoader;
        // Create message.yml from the shipped default on first run, then read it.
        try {
            loadFromPath();
        } catch (IOException ioe) {
            if(ioe instanceof FileNotFoundException){
                // skip if resource getBoolean default empty(no message.yml file found)
                exceptionHandler.skipPlayerMessageLoad();
                return;
            }
            loggerService.error("Error when creating message.yml file. " + ioe.getMessage());
            exceptionHandler.handlePluginError();
        }
        loadFromResource(
                localeConfig.getLanguageChain()
        );
        // Load system messages
        loadSystemMessagesFromResource(
                localeConfig.getLanguageChain()
        );
    }
    @Override
    public String getMessage(String key) {
       return getMessage(key, Constants.DEFAULT_UPPERCASE);
    }

    @Override
    public String getMessage(String key, String lang) {
        ConfigData data = messages.get(lang);
        if (data == null) {
            data = messages.get(Constants.DEFAULT_UPPERCASE);
        }
        if (data == null) {
            return "MESSAGE_MISSING<" + key + " with " + lang + ">";
        }
        return data.getString(key, "MESSAGE_MISSING<" + key + " with " + lang + ">");
    }

    @Override
    public String getSystemMessage(String key) {
        return getSystemMessage(key, localeConfig.getLanguage());
    }

    @Override
    public String getSystemMessage(String key, String lang) {
        ConfigData data = systemMessages.get(lang);
        if (data == null) {
            data = systemMessages.get(Constants.DEFAULT_UPPERCASE);
        }
        if (data == null) {
            return "SYSTEM_MESSAGE_MISSING<" + key + " with " + lang + ">";
        }
        return data.getString(key, "SYSTEM_MESSAGE_MISSING<" + key + " with " + lang + ">");
    }

    @Override
    public String getMessage(MessageTemplate template, String lang) {
        String key = template.getKey();
        // Check system messages first, then custom messages
        ConfigData systemData = systemMessages.get(lang);
        if (systemData == null) {
            systemData = systemMessages.get(Constants.DEFAULT_UPPERCASE);
        }
        if (systemData != null) {
            String msg = systemData.getString(key, null);
            if (msg != null) return msg;
        }
        // Check custom messages
        ConfigData customData = messages.get(lang);
        if (customData == null) {
            customData = messages.get(Constants.DEFAULT_UPPERCASE);
        }
        if (customData == null) {
            return "MESSAGE_MISSING<" + key + " with " + lang + ">";
        }
        return customData.getString(key, "MESSAGE_MISSING<" + key + " with " + lang + ">");
    }

    private void loadFromPath() throws IOException {
        // Create message.yml with the bootstrap chain (JVM language first) so the on-disk file
        // matches the language used by the main config file on first run.
        messages.put(Constants.DEFAULT_UPPERCASE, configLoader.loadOrCreate(
                CONFIG_BASE_NAME_MESSAGES,
                localeConfig.getBootstrapLanguageChain()
        ));
    }

    private BatchActionResult<String> loadFromResource(List<String> languages) {
        AtomicBoolean isAllLoaded = new AtomicBoolean(true);
        List<String> successLoadLangs = new ArrayList<>();
        languages.stream().distinct().forEach(lang -> {
            try{
                ConfigData configData = configLoader.load(PathUtil.buildResourcePath(
                        CONFIG_BASE_NAME_MESSAGES, lang
                ), SourceType.RESOURCE_ONLY);
                messages.put(lang, configData);
                successLoadLangs.add(lang);
            }catch (Exception e){
                isAllLoaded.set(false);
            }
        });
        languages.removeAll(successLoadLangs);
        return BatchActionResult.success(isAllLoaded.get(), successLoadLangs, new ArrayList<>(languages));
    }

    private void loadSystemMessagesFromResource(List<String> languages) {
        languages.stream().distinct().forEach(lang -> {
            try {
                ConfigData configData = configLoader.load(PathUtil.buildResourcePath(
                        CONFIG_BASE_NAME_SYSTEM_MESSAGES, lang
                ), SourceType.RESOURCE_ONLY);
                systemMessages.put(lang, configData);
            } catch (Exception e) {
                loggerService.debug("Failed to load system messages for language: " + lang);
            }
        });
    }

    @Override
    public boolean isLangExist(String lang){
        return messages.containsKey(lang);
    }

    @Override
    public void reload() throws IOException {
        messages.clear();
        systemMessages.clear();
        loadFromPath();
        loadFromResource(
                localeConfig.getLanguageChain()
        );
        loadSystemMessagesFromResource(
                localeConfig.getLanguageChain()
        );
    }

    @Override
    public ConfigData getConfigData() {
        return this.messages.get(Constants.DEFAULT_UPPERCASE);
    }

    @Override
    public String getConfigBaseName() {
        return CONFIG_BASE_NAME_MESSAGES;
    }
}

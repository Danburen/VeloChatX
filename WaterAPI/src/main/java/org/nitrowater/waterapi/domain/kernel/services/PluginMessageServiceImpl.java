package org.nitrowater.waterapi.domain.kernel.services;

import org.nitrowater.waterapi.domain.config.application.SourceType;
import org.nitrowater.waterapi.domain.shared.common.KernelMessage;
import org.nitrowater.waterapi.domain.shared.common.MessageTemplate;
import org.nitrowater.waterapi.domain.shared.config.ConfigData;
import org.nitrowater.waterapi.domain.shared.config.FileConfigData;
import org.nitrowater.waterapi.domain.kernel.ConfigLoader;
import org.nitrowater.waterapi.domain.kernel.KernelEventHandler;
import org.nitrowater.waterapi.domain.kernel.LocaleConfig;
import org.nitrowater.waterapi.domain.logger.LoggerService;
import org.nitrowater.waterapi.utils.PathUtil;

import java.io.IOException;
import java.text.MessageFormat;
import java.util.HashMap;
import java.util.Map;

public class PluginMessageServiceImpl implements PluginMessageService{
    private final LoggerService loggerService;
    private final ConfigLoader configLoader;
    private final KernelEventHandler handler;
    private final LocaleConfig localeConfig;

    private final ConfigData kernelMessages;
    private final Map<String, ConfigData> localeMsgs = new HashMap<>();

    private String lastLang;

    public PluginMessageServiceImpl(LoggerService loggerService, LocaleConfig localeConfig,
                                    ConfigLoader configLoader, KernelEventHandler handler) {
        this.configLoader = configLoader;
        this.loggerService = loggerService;
        this.localeConfig = localeConfig;
        this.handler = handler;

        kernelMessages = load(localeConfig.getLanguage(), configLoader, loggerService, handler);
    }

    private ConfigData load(
            String lang,
            ConfigLoader configLoader,
            LoggerService loggerService,
            KernelEventHandler handler) {
        lastLang = lang;
        ConfigData msgMap = new FileConfigData(new HashMap<>());

        try {
            msgMap = configLoader.load(
                    PathUtil.buildResourcePath("default", lang),
                    SourceType.RESOURCE_ONLY
            );
        } catch (IOException e) {
            try {
                msgMap = configLoader.load(
                        PathUtil.buildResourcePath("default", "zh"),
                        SourceType.RESOURCE_ONLY
                );
            } catch (IOException e1) {
                loggerService.error("Failed to loadFile default plugin messages, please check jar integration!");
                handler.handlePluginError();
            }
            loggerService.warning(
                    "Failed to loadFile plugin messages for language: " + lang + " Cause: " + e.getMessage() + ", Using en as fallback");
        }

        try{
            ConfigData localeData = configLoader.load(
                    PathUtil.buildResourcePath("locale", lang),
                    SourceType.RESOURCE_ONLY
            );
            msgMap.mergeData(localeData);
            this.localeMsgs.put(lang, localeData);
        } catch (IOException e) {
            loggerService.debug("Failed to plugin side messages, try load default plugin unique messages.");
            return msgMap;
        }
        return msgMap;
    }


    @Override
    public void reload(){
        String currentLang = localeConfig.getLanguage();
        if(lastLang.equals(currentLang)) {
            return;
        }

        this.kernelMessages.clear();
        this.kernelMessages.mergeData(load(
                currentLang,
                configLoader,
                loggerService,
                handler
        ));

        loggerService.info(
                getPluginMessage(KernelMessage.PLUGIN_MESSAGE_CHANGED),
                lastLang,
                localeConfig.getLanguage()
        );
    }

    @Override
    public String getPluginMessage(String key) {
        return kernelMessages.getString(
                key,
                "PLUGIN_MESSAGE_MISSING<" + key + " with " + localeConfig.getLanguage() + ">"
        );
    }

    @Override
    public String getPluginMessage(String key, Object... args) {
        return MessageFormat.format(this.getPluginMessage(key), args);
    }

    @Override
    public void loadLocale(String lang) throws IOException {
        if(!localeMsgs.containsKey(lang)) {
            try{
                localeMsgs.put(
                        lang,
                        configLoader.load(
                                PathUtil.buildResourcePath("locale", lang),
                                SourceType.RESOURCE_ONLY
                        )
                );
            } catch (IOException e) {
                // No per-locale override shipped - not an error, default messages are used.
                loggerService.debug("No locale override for " + lang + ", using default messages: " + e.getMessage());
            }
        }
    }

    @Override
    public String getPluginMessage(MessageTemplate templateKey) {
        // Prefer the per-locale override, then fall back to the default kernel messages.
        ConfigData localeData = localeMsgs.get(localeConfig.getLanguage());
        if (localeData != null) {
            String msg = localeData.getString(templateKey.getKey(), null);
            if (msg != null) {
                return msg;
            }
        }
        return getPluginMessage(templateKey.getKey());
    }

    @Override
    public String getPluginMessage(MessageTemplate messageTemplate, Object... args) {
        return MessageFormat.format(this.getPluginMessage(messageTemplate), args);
    }

}

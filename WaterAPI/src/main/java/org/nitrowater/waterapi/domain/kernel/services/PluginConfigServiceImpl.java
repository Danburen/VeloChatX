package org.nitrowater.waterapi.domain.kernel.services;

import org.nitrowater.waterapi.domain.shared.config.ConfigData;
import org.nitrowater.waterapi.domain.kernel.ConfigLoader;
import org.nitrowater.waterapi.domain.kernel.KernelEventHandler;
import org.nitrowater.waterapi.domain.kernel.LocaleConfig;
import org.nitrowater.waterapi.domain.logger.LoggerService;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

public class PluginConfigServiceImpl implements PluginConfigService {
    private ConfigData configData;
    private final LoggerService loggerService;
    private final ConfigLoader configLoader;
    private final LocaleConfig localeConfig;

    private static final String CONFIG_BASE_NAME = "config";
    private static final List<String> LOCALE_FALLBACK_CHAIN = List.of("en");
    private final KernelEventHandler kernelEventHandler;

    /**
     * Language chain used to locate the shipped default config.yml.
     */
    private static List<String> defaultLanguageChain() {
        return List.of(
                Locale.getDefault().getLanguage(), // default jvm language
                Locale.ENGLISH.getLanguage()
        );
    }

    public PluginConfigServiceImpl(ConfigLoader configLoader, LoggerService loggerService, KernelEventHandler kernelEventHandler) {
        this.loggerService = loggerService;
        this.configLoader = configLoader;
        this.kernelEventHandler = kernelEventHandler;
        // Configs: create config.yml from the shipped default on first run, then read it.
        try {
            configData = configLoader.loadOrCreate(CONFIG_BASE_NAME, defaultLanguageChain());
        } catch (IOException e) {
            this.loggerService.warning("Failed to load config.yml, please check the file.");
            kernelEventHandler.handlePluginError();
        }
        // Prefer the language configured in config.yml, falling back to the JVM language.
        String configuredLocale = configData != null
                ? configData.getString("locale", Locale.getDefault().getLanguage())
                : Locale.getDefault().getLanguage();
        this.localeConfig = new LocaleConfig(
                configuredLocale,
                LOCALE_FALLBACK_CHAIN
        );
    }

    @Override
    public ConfigData getConfigData() {
        return configData;
    }

    @Override
    public String getConfigBaseName() {
        return CONFIG_BASE_NAME;
    }

    @Override
    public boolean isPlayerLocale() {
        return "locale".equals(configData.getString("player-locale", "global"));
    }

    @Override
    public void reload() throws IOException {
        this.configData = configLoader.loadOrCreate(CONFIG_BASE_NAME, defaultLanguageChain());
        String newLocale = this.configData.<String>getOptional("locale")
                .orElse(Locale.getDefault().getLanguage());
        this.localeConfig.setLanguage(newLocale);
        kernelEventHandler.handleKernelConfigUpdate();
    }

    @Override
    public LocaleConfig getLocaleConfig() {
        return this.localeConfig;
    }
}

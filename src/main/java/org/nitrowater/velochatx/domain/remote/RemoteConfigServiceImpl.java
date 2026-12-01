package org.nitrowater.velochatx.domain.remote;

import org.nitrowater.waterapi.domain.infra.io.file.FileExtension;
import org.nitrowater.waterapi.domain.kernel.ConfigLoader;
import org.nitrowater.waterapi.domain.kernel.LocaleConfig;
import org.nitrowater.waterapi.domain.logger.LoggerService;
import org.nitrowater.waterapi.domain.shared.config.Config;
import org.nitrowater.waterapi.domain.shared.config.ConfigData;
import org.nitrowater.waterapi.domain.shared.config.FileConfigData;

import java.io.IOException;
import java.util.HashMap;

/** Owns {@code remote.yml}, managed by the kernel like {@code broadcast.yml}. */
public final class RemoteConfigServiceImpl implements RemoteConfigService {

    private static final String BASE_NAME = "remote";

    private final ConfigLoader configLoader;
    private final LocaleConfig localeConfig;
    private final LoggerService loggerService;
    private volatile Config config;

    public RemoteConfigServiceImpl(ConfigLoader configLoader, LocaleConfig localeConfig,
                                   LoggerService loggerService) {
        this.configLoader = configLoader;
        this.localeConfig = localeConfig;
        this.loggerService = loggerService;
        this.config = loadConfig();
    }

    @Override
    public Config getConfig() {
        return config;
    }

    @Override
    public void updateConfig(Config config) {
        if (config != null) {
            this.config = config;
        }
    }

    @Override
    public ConfigData getConfigData() {
        return config.getConfigData();
    }

    @Override
    public String getConfigBaseName() {
        return BASE_NAME;
    }

    @Override
    public FileExtension getConfigExtension() {
        return FileExtension.YML;
    }

    @Override
    public void reload() {
        updateConfig(loadConfig());
    }

    private Config loadConfig() {
        if (configLoader == null || localeConfig == null) {
            loggerService.warning("Remote config loader unavailable, using defaults.");
            return emptyConfig();
        }
        try {
            return new Config(configLoader.loadOrCreate(BASE_NAME, localeConfig.getLanguageChain()));
        } catch (IOException e) {
            loggerService.warning("Remote config is unavailable, using defaults: " + e.getMessage());
            return emptyConfig();
        }
    }

    private static Config emptyConfig() {
        return new Config(new FileConfigData(new HashMap<>()));
    }
}

package cn.nitrowater.velochatx.domain.remote.config;

import cn.nitrowater.velochatx.domain.shared.Initializable;
import cn.nitrowater.waterapi.domain.config.application.ConfigService;
import cn.nitrowater.waterapi.domain.infra.io.file.FileExtension;
import cn.nitrowater.waterapi.domain.kernel.ConfigLoader;
import cn.nitrowater.waterapi.domain.kernel.LocaleConfig;
import cn.nitrowater.waterapi.domain.logger.LoggerService;
import cn.nitrowater.waterapi.domain.shared.config.Config;
import cn.nitrowater.waterapi.domain.shared.config.ConfigData;
import cn.nitrowater.waterapi.domain.shared.config.FileConfigData;
import lombok.Getter;

import java.io.IOException;
import java.util.HashMap;

/**
 * Owns {@code remote.yml}, managed by the kernel like {@code broadcast.yml}.
 */
public final class RemoteConfigService implements ConfigService, Initializable {

    private static final String BASE_NAME = "remote";

    private final ConfigLoader configLoader;
    private final LocaleConfig localeConfig;
    private final LoggerService loggerService;
    @Getter
    private volatile Config config;

    public RemoteConfigService(ConfigLoader configLoader, LocaleConfig localeConfig,
                               LoggerService loggerService) {
        this.configLoader = configLoader;
        this.localeConfig = localeConfig;
        this.loggerService = loggerService;
    }

    private static Config emptyConfig() {
        return new Config(new FileConfigData(new HashMap<>()));
    }

    @Override
    public void init() {
        if (config == null) {
            this.config = loadConfig();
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
        this.config = loadConfig();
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
}

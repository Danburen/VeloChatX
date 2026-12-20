package cn.nitrowater.waterapi.domain.kernel.services;

import cn.nitrowater.waterapi.domain.config.application.ConfigService;
import cn.nitrowater.waterapi.domain.config.application.Configuration;
import cn.nitrowater.waterapi.domain.shared.config.ConfigData;
import cn.nitrowater.waterapi.domain.kernel.LocaleConfig;

import java.util.Locale;

public interface PluginConfigService extends ConfigService {
    /**
     * Return configs loadFile from config.yml
     *
     * @return {@link Configuration}
     */
    ConfigData getConfigData();

    /**
     * Return the config files player local
     *
     * @return {@link Locale}
     */
    boolean isPlayerLocale();

    /**
     * Return config locale
     * @return {@link LocaleConfig}
     */
    LocaleConfig getLocaleConfig();
}

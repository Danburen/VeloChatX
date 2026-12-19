package org.nitrowater.waterapi.domain.shared.service;

import org.nitrowater.waterapi.domain.shared.config.Config;
import org.nitrowater.waterapi.domain.shared.config.ConfigKey;

/**
 * A service that holder main business.
 * <p>a service contains it's self-used configs and can be reloadable</p>
 * @param <K>   Type of {@link ConfigKey} belongs to this service
 */
public interface ConfigurableService<K extends ConfigKey> extends Service {
    /**
     * Return a service config
     * @return  {@link Config}
     */
    Config getConfig();

    /**
     * Return a config value
     * @param key   {@link K} config key
     * @return      value of that config
     * @param <T>   type of config value
     */
    default  <T> T getConfig(K key){
       return getConfig().get(key);
    };

    default Boolean getBooleanConfig(K key) {
        return getConfig(key);
    }
}

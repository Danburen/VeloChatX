package org.nitrowater.waterapi.domain.shared.config;

import java.util.Collection;
import java.util.List;

/**
 * A class to handle config data and bind with {@link ConfigKey} to get the value of the config data.
 * <p>one {@link Config} getBoolean bind to one {@link ConfigData}, using <code>Reference Passing</code>
 * <code>Shared Mutable State</code> and <code>Memory Sharing</code> hold one single config data</p>
 */
public class Config{
    private final ConfigData configData;

    public Config(ConfigData configData) {
        this.configData = configData;
    }

    public static Config fromConfigData(ConfigData configData) {
        return new Config(configData);
    }


    @SuppressWarnings("unchecked")
    public <T> T get(ConfigKey key) {
        return (T) this.configData.get(key.getKey(), key.getDefaultValue());
    }

    public <T> T get(String key, T defaultValue) {
        return this.configData.get(key, defaultValue);
    }

    public <T> T get(List<String> friendlyKeys, T defaultValue) {
        return this.configData.get(friendlyKeys, defaultValue);
    }

    /**
     * Get config boolean value
     * @param key   {@link ConfigKey} config key
     * @return  value of that config
     */
    public Boolean getBoolean(ConfigKey key) {
        return get(key);
    }

    /**
     * Get config list value
     * @param key   {@link ConfigKey} config key
     * @return      value of that config
     * @param <T>   type of config value
     */
    public <T> List<T> getList(ConfigKey key) {
        return this.configData.get(key.getKey(), List.of());
    }

    /**
     * Get config list value with default
     * @param s             config key
     * @param collection    default collection
     * @return              value of that config
     * @param <E>           type of config value
     */
    public <E> Collection<E> getCollection(String s, Collection<E> collection) {
        return this.configData.get(s, collection);
    }

    /**
     * Get config value by {@link ConfigKey} with default value
     * @param configKey     {@link ConfigKey} config key
     * @param defaultValue  default value
     * @return              value of that config
     */
    public String get(ConfigKey configKey, String defaultValue) {
        return this.configData.get(configKey.getKey(), defaultValue);
    }

    /**
     * The raw config data backing this view.
     *
     * @return the underlying {@link ConfigData}
     */
    public ConfigData getConfigData() {
        return this.configData;
    }
}

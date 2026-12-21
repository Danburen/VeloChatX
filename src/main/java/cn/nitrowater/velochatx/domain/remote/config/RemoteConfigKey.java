package cn.nitrowater.velochatx.domain.remote.config;

import cn.nitrowater.velochatx.domain.remote.RemoteDefaults;
import cn.nitrowater.waterapi.domain.shared.config.ConfigKey;

/**
 * User-facing keys of {@code remote.yml}; protocol values live in {@link RemoteDefaults}.
 */
public enum RemoteConfigKey implements ConfigKey {
    ENABLED("enable", false),
    ENDPOINT("endpoint", "");

    private final String key;
    private final Object defaultValue;

    RemoteConfigKey(String key, Object defaultValue) {
        this.key = key;
        this.defaultValue = defaultValue;
    }

    @Override
    public String getKey() {
        return key;
    }

    @Override
    public Object getDefaultValue() {
        return defaultValue;
    }
}

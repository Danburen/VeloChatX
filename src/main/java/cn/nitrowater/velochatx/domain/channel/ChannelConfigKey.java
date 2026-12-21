package cn.nitrowater.velochatx.domain.channel;

import cn.nitrowater.waterapi.domain.shared.config.ConfigKey;

import java.util.HashMap;

/**
 * Configuration keys for channel settings.
 * <p>
 * These keys correspond to entries in {@code config.yml} under the
 * {@code channels} section.
 * </p>
 *
 * @author Danburen
 * @since 2.1.0
 */
public enum ChannelConfigKey implements ConfigKey {
    GLOBAL("channels.global", true),
    CHANNEL_LIST("channels.channel-list", new HashMap<String, Object>()),
    ;

    private final String key;
    private final Object defaultValue;

    ChannelConfigKey(String key, Object defaultValue) {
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

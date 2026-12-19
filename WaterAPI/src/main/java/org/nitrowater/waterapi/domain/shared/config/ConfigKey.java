package org.nitrowater.waterapi.domain.shared.config;

import java.util.List;

public interface ConfigKey {
    /**
     * Get a config-field key
     * @return  string key
     */
    String getKey();

    /**
     * Get a config-field friendly keys
     * @return  {@link List} list keys
     */
    default List<String> getFriendlyKeys(){
        return List.of(getKey());
    };

    /**
     * Get default value if key config not loaded or not found
     * @return  default value
     */
    Object getDefaultValue();
}

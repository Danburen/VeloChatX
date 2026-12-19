package org.nitrowater.waterapi.domain.shared.config;

import lombok.Getter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.nitrowater.waterapi.utils.DataMapperUtil;
import org.nitrowater.waterapi.utils.StringUtil;

import java.util.*;

@Getter
public class FileConfigData implements ConfigData {
    private final Map<String, Object> data;
    private final Set<String> defaultKeys = new HashSet<>();

    public FileConfigData(Map<String, Object> data) {
        this.data = data;
    }

    @Override
    public <T> T get(String path, @NotNull T defaultVal) {
        if(StringUtil.isBlank(path)){
            defaultKeys.add(path);
            return defaultVal;
        }
        Object value = get(path, data);
        if (value == null) {
            defaultKeys.add(path);
            return defaultVal;
        }
        try {
            return DataMapperUtil.toValue(value, defaultVal);
        } catch (IllegalArgumentException e){
            defaultKeys.add(path);
            return defaultVal;
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> @Nullable T getRaw(String key) {
        Object value = get(key, data);
        return (T) value;
    }

    @Override
    public String getString(String key, String defaultValue) {
        Object value = get(key, data);
        if (value == null) {
            defaultKeys.add(key);
            return defaultValue;
        }
        try {
            return (String) value;
        } catch (ClassCastException e){
            defaultKeys.add(key);
            return defaultValue;
        }
    }

    @Override
    public final Boolean getBoolean(String path, Boolean defaultVal){
        return get(path,defaultVal);
    }

    @Override
    public void set(@NotNull String key, Object val){
        String[] keys= key.split("\\.");
        Map<String,Object> map = (Map<String,Object>) DataMapperUtil.getHashMapData(keys, data);
        if (map != null) {
            map.put(keys[keys.length - 1], val);
        }
    }

    @Override
    public void clear() {
        this.data.clear();
    }

    @Override
    public ConfigData putAllData(HashMap<String, Object> data) {
        this.data.putAll(data);
        return this;
    }

    @Override
    public ConfigData mergeData(ConfigData other) {
        this.data.putAll(other.getData());
        return this;
    }

    @Override
    public <T> Optional<T> getOptional(String key) {
        return Optional.ofNullable((T) data.get(key));
    }

    @Override
    public boolean containsKey(String key) {
        return data.containsKey(key);
    }

    @Override
    public List<String> getStringList(String key, List<String> defaultVal) {
        return get(key, defaultVal);
    }

    @Override
    public <T> T get(List<String> friendlyKeys, T defaultValue) {
        if (friendlyKeys == null || friendlyKeys.isEmpty()) {
            return defaultValue;
        }

        for (String key : friendlyKeys) {
            Object value = this.getRaw(key);
            if (value != null) {
                try {
                    return (T) value;
                } catch (ClassCastException e) {
                    continue;
                }
            }
        }
        return defaultValue;
    }

    @Override
    public <T> T getResolvedLegacyValue(String legacyKey, String newKey, T defaultValue) {
        T legacy = this.getRaw(legacyKey);
        T neu = this.getRaw(newKey);
        if (legacy != null) {
            return legacy;
        }
        if (neu != null) {
            return neu;
        }
        return defaultValue;
    }


    private Object get(String path, Map<String,Object> data){
        // Flat keys are stored verbatim - e.g. .properties entries such as
        // "init.config-files-load-message". Check the literal key before treating
        // '.' as a nested-path separator, otherwise those entries can never resolve.
        if (data.containsKey(path)) {
            return data.get(path);
        }
        String[] keys = path.split("\\.");
        return getHashMapData(keys,data);
    }

    @SuppressWarnings("unchecked")
    private Object getHashMapData(String[] keys, Map<String,Object> data){
        Object currentData = data;
        for (String key : keys) {
            if (currentData instanceof Map) {
                Map<String, Object> currentMap = (Map<String, Object>) currentData;
                if (currentMap.containsKey(key)) {
                    currentData = currentMap.get(key);
                } else {
                    return null;
                }
            } else if (currentData instanceof List<?> currentList) {
                try {
                    int index = Integer.parseInt(key);
                    if (index >= 0 && index < currentList.size()) {
                        currentData = currentList.get(index);
                    } else {
                        return null;
                    }
                } catch (NumberFormatException e) {
                    return null;
                }
            } else {
                return null;
            }
        }
        return currentData;
    }
}

package org.nitrowater.waterapi.domain.shared.config;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface ConfigData {
    /**
     * Get data from config file(source file .yml)
     * <p>path separate by "." </p>
     * <p>if it could not get the data from path, this will return default instead of null</p>
     *
     * @param path data key path
     * @param defaultVal default value when get null
     * @return data
     * @throws IllegalArgumentException if the value not can be converted to target type
     */
    <T> T get(String path,@NotNull T defaultVal);

    /**
     * Raw get a value
     *
     * <p><b>Unrecommended</b>, using {@link #get(String, Object)} or
     * {@link #getOptional(String)} instead for safer get</p>
     * @param key   key
     * @return      data, null if key isn't exists
     * @param <T>   data type
     * @throws ClassCastException if the value can't cast to target type
     */
    @Nullable <T> T getRaw(String key);

    /**
     * Get a string value from data
     * @param key data key
     * @param defaultValue default value when data not exists
     * @return String data
     */
    String getString(String key, String defaultValue);

    /**
     * Get a boolean value from data
     * @param path data key
     * @param defaultVal default value when data not exists
     * @return {@link Boolean} data
     */
    Boolean getBoolean(String path, Boolean defaultVal);

    /**
     * Temporary set a value, would not change the config file
     * @param key value key path
     * @param val value
     */
    void set(@NotNull String key, Object val);

    /**
     * Clear data and file
     */
    void clear();

    /**
     * Put all data to config data, would overwrite the old data
     * @param data {@link HashMap} data
     * @return updated {@link ConfigData} from origin
     */
    ConfigData putAllData(HashMap<String, Object> data);

    /**
     * Merge another config data, other data will overwrite old data if key already exists
     * @param other {@link ConfigData} other config data
     * @return  updated {@link ConfigData} from origin
     */
    ConfigData mergeData(ConfigData other);

    /**
     * Return a set of default value used key-value's key
     * @return {@link Set}
     */
    Set<String> getDefaultKeys();

    /**
     * Return hash map data
     * @return {@link Map}
     */
    Map<String, Object> getData();

    <T> Optional<T> getOptional(String key);

    /**
     * Whether a key getBoolean existing
     * @param key target key
     * @return boolean
     */
    boolean containsKey(String key);

    /**
     * Return a list of string value, if not exists return default value
     * @param key           target key
     * @param defaultVal    default value when key not exists
     * @return  List of string value
     */
    List<String> getStringList(String key, List<String> defaultVal);

    /**
     * Get data from config file(source file .yml)
     * <p>path separate by "." </p>
     * <p>if it could not get the data from path, this will return default instead of null</p>
     * <p>will traverse checking all keys, return the first available key-value value, if all the
     * keys are checked and no value available will return <code>default value</code></p>
     *
     * <p>If {@link ClassCastException} getBoolean occurred, will pass current traverse loop and continue to next</p>
     * @param friendlyKeys {@link List} data keys path list
     * @param defaultValue default value when get null
     * @return data
     */
    <T> T get(List<String> friendlyKeys, T defaultValue);

    /**
     * Get a value by a key. will first check and get legacy key, if the legacy is exists, return the legacy one,
     * otherwise return the new key value, if both not exists will return default value
     * @param legacyKey     legacy key of value
     * @param newKey        new key of value
     * @param defaultValue  default value when both key not exists
     * @return              value of the key
     * @param <T>           type of value
     */
    <T> T getResolvedLegacyValue(String legacyKey, String newKey, T defaultValue);
}

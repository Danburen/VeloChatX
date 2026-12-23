package cn.nitrowater.waterapi.domain.config.application;

import cn.nitrowater.waterapi.domain.config.migration.ConfigMigrationManager;
import cn.nitrowater.waterapi.domain.infra.io.file.FileExtension;
import cn.nitrowater.waterapi.domain.shared.config.ConfigData;
import cn.nitrowater.waterapi.domain.shared.common.SemVer;
import cn.nitrowater.waterapi.domain.shared.config.ConfigKey;
import cn.nitrowater.waterapi.utils.diff.ConfigDiff;

import java.io.IOException;
import java.util.List;

/**
 * A config service that may read config at the time when plugin getting loading
 * as maintainer for config
 * <p>usually one config service bind one to one config file or config file series (with i18n)</p>
 */
public interface ConfigService extends Reloadable {
    /**
     * Config file version from {@code config-version}, or {@code 0.0.0} when absent.
     *
     * @return the recorded SemVer
     */
    default SemVer getConfigVersion() {
        return SemVer.parse(getConfigData()
                .getString(ConfigMigrationManager.VERSION_KEY, "0.0.0"));
    }
    /**
     * Return config data
     * @return {@link ConfigData}
     */
    ConfigData getConfigData();

    /**
     * Return config file basename
     * @return {@link String} basename
     */
    String getConfigBaseName();

    /**
     * File extension of this config file. Used by the self-update (supplement) machinery to
     * locate the on-disk file and the shipped default, and to pick the matching parser.
     *
     * @return the file extension (defaults to {@link FileExtension#YML})
     */
    default FileExtension getConfigExtension() {
        return FileExtension.YML;
    }

    /**
     * Return a config value
     * @param key   {@link ConfigKey} key
     * @return      {@link T} result
     * @param <T>   type of config
     */
    @SuppressWarnings("unchecked")
    default  <T> T get(ConfigKey key) {
        return (T) getConfigData().get(key.getKey(), key.getDefaultValue());
    };

    /**
     * Self-update this config file towards the shipped default: add keys the user is
     * missing and overwrite values that changed, <b>preserving comments and user-only keys</b>.
     *
     * @param updater the updater providing file access
     * @return the update result; {@code changed=false} when the file is already up to date
     * @throws IOException when the file cannot be read or written
     */
    default ConfigUpdateResult supplement(ConfigFileUpdater updater) throws IOException {
        return updater.update(getConfigBaseName());
    }

    /**
     * Whether this config file supports self-update (supplement).
     * <p>Self-update merges the shipped default into the on-disk file and is currently
     * implemented for YAML only, so non-YAML formats are excluded by default. Language
     * families (e.g. the message files) may also opt out: the on-disk file is a
     * language-agnostic default while the shipped source is per-language, so a merge is
     * not meaningful.</p>
     *
     * @return {@code true} when {@link #supplement(ConfigFileUpdater)} may be applied
     */
    default boolean isSelfUpdatable() {
        return getConfigExtension() == FileExtension.YML;
    }
}

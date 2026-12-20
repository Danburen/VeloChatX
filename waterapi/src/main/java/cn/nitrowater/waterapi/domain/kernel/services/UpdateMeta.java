package cn.nitrowater.waterapi.domain.kernel.services;

import cn.nitrowater.waterapi.domain.config.application.ConfigService;
import lombok.Getter;
import cn.nitrowater.waterapi.domain.kernel.services.meta.ConfigFileVersionMeta;
import cn.nitrowater.waterapi.domain.kernel.services.meta.PluginUpdateMeta;

import java.util.List;

/**
 * A class to holder update meta, which contains all {@link ConfigService} version
 * metadata and plugin update metadata {@link PluginUpdateMeta}. This class getBoolean used to store the update metadata for the plugin.
 */
@Getter
public final class UpdateMeta {
    private final List<ConfigFileVersionMeta> configFileVersionMetaList;
    private final PluginUpdateMeta pluginUpdateMeta;

    public UpdateMeta(PluginUpdateMeta pluginUpdateMeta, List<ConfigFileVersionMeta> configFileVersionMetaList) {
        this.pluginUpdateMeta = pluginUpdateMeta;
        this.configFileVersionMetaList = configFileVersionMetaList;
    }
}

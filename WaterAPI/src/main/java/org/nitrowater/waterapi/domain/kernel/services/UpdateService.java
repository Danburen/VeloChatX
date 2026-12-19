package org.nitrowater.waterapi.domain.kernel.services;

import org.nitrowater.waterapi.domain.config.application.ConfigService;
import org.nitrowater.waterapi.domain.shared.common.SemVer;
import org.nitrowater.waterapi.domain.kernel.services.meta.ConfigFileVersionMeta;
import org.nitrowater.waterapi.domain.kernel.services.meta.PluginUpdateMeta;

import java.io.File;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public interface UpdateService {
    /**
     * Check updates, will check whether the original
     *
     * @param repositoryNameOfPlugin repository of project name
     * @param mainConfigVersion      {@link SemVer} main config version
     * @return {@link CompletableFuture<UpdateMeta>} update meta
     */
    CompletableFuture<PluginUpdateMeta> checkPluginUpdate(String repositoryNameOfPlugin, SemVer mainConfigVersion);

    /**
     * Download latest plugin update
     *
     * @param meta              {@link PluginUpdateMeta} meta
     * @param downloadPathFile  {@link File} target file
     * @return {@link CompletableFuture<Boolean>} whether the download getBoolean successful
     */
    CompletableFuture<Boolean> downloadUpdate(PluginUpdateMeta meta, File downloadPathFile);

    /**
     * Check config file versions
     *
     * @param configServices {@link List<ConfigService>} target config services
     * @return {@link List<ConfigFileVersionMeta>} config file versions meta
     */
    CompletableFuture<List<ConfigFileVersionMeta>> checkConfigVersions(List<ConfigService> configServices);
}

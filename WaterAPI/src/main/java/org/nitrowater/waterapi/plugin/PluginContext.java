package org.nitrowater.waterapi.plugin;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.io.File;

/**
 * A class to holder plugin context
 * it contains {@link PluginMeta} and data folder{@link File}
 *
 */
@Getter
@RequiredArgsConstructor
public final class PluginContext {
    private final PluginMeta meta;
    private final File dataFolder;

    public String getPluginName(){
        return meta.getName();
    }
}

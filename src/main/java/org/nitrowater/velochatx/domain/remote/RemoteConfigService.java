package org.nitrowater.velochatx.domain.remote;

import org.nitrowater.waterapi.domain.config.application.ConfigService;
import org.nitrowater.waterapi.domain.shared.config.Config;

/** Managed config file for NitroWater remote monitoring ({@code remote.yml}). */
public interface RemoteConfigService extends ConfigService {

    /** @return the current, live view of {@code remote.yml} */
    Config getConfig();

    /** Replace the live config view (used on reload). */
    void updateConfig(Config config);
}

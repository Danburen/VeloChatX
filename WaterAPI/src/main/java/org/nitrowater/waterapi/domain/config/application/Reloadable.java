package org.nitrowater.waterapi.domain.config.application;

import java.io.IOException;

public interface Reloadable {
    /**
     * Reload
     * @throws IOException when reload occurred exception
     */
    void reload() throws IOException;
}

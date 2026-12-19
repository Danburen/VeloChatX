package org.nitrowater.waterapi.domain.kernel.application;

import lombok.Getter;
import org.nitrowater.waterapi.domain.shared.config.Config;
import org.nitrowater.waterapi.domain.shared.service.Event;

@Getter
public class KernelConfigUpdateEvent implements Event {
    private final Config config;
    public KernelConfigUpdateEvent(Config kernelConfig) {
        this.config = kernelConfig;
    }
}

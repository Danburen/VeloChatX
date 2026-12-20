package cn.nitrowater.waterapi.domain.kernel.application;

import lombok.Getter;
import cn.nitrowater.waterapi.domain.shared.config.Config;
import cn.nitrowater.waterapi.domain.shared.service.Event;

@Getter
public class KernelConfigUpdateEvent implements Event {
    private final Config config;
    public KernelConfigUpdateEvent(Config kernelConfig) {
        this.config = kernelConfig;
    }
}

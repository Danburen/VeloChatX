package org.nitrowater.waterapi.domain.kernel.application;

import lombok.Builder;
import lombok.Getter;
import org.nitrowater.waterapi.domain.banner.BannerContext;

@Getter
@Builder
public class BannerContextProvider implements BannerContext {
    private final String pluginName;
    private final String version;
    private final String author;
}

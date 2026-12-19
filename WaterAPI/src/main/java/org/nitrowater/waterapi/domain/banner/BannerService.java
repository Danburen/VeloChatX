package org.nitrowater.waterapi.domain.banner;

public interface BannerService {
    /**
     * Logging a banner
     * @param title     title
     * @param ctx       {@link BannerContext} banner context
     */
    void showBanner(String title, BannerContext ctx);
}

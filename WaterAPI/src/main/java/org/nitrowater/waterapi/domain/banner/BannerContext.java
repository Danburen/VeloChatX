package org.nitrowater.waterapi.domain.banner;

/**
 * A class to holder banner context, including plugin name, version, author, and asciis liner text type.
 */
public interface BannerContext {
    String getPluginName();
    String getVersion();
    String getAuthor();
}

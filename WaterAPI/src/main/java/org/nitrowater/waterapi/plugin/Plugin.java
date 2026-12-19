package org.nitrowater.waterapi.plugin;

import org.nitrowater.waterapi.domain.kernel.Kernel;

import java.io.File;

/**
 * Core plugin interface.
 * <p>
 * Defines the minimal contract that all plugins must implement.
 * Platform-specific base classes (WaterPlugin, BukkitPlugin) handle
 * the Kernel lifecycle and platform integration.
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 */
public interface Plugin {

    /**
     * Get the kernel instance for this plugin.
     *
     * @return the kernel
     */
    Kernel getKernel();

    /**
     * Get the plugin's data folder.
     *
     * @return the data folder
     */
    File getDataFolder();

    /**
     * Called when the plugin is being disabled due to an abort error.
     * <p>
     * This method is invoked when a critical error occurs during plugin
     * initialization or operation, and the plugin must be disabled to prevent
     * further issues. Implementations should perform any necessary cleanup
     * and logging in this method.
     * </p>
     */
    default void onAbortError(){
        this.disable();
    };

    /**
     * disable current plugin, this method is called when the plugin is being disabled due to an abort error.
     * <p>
     * Implementations should perform any necessary cleanup and logging in this method.
     * </p>
     */
    void disable();
}

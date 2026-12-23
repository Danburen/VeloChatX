package cn.nitrowater.waterapi.plugin;

import cn.nitrowater.waterapi.domain.kernel.Kernel;
import cn.nitrowater.waterapi.domain.spi.ConsoleOutput;
import cn.nitrowater.waterapi.domain.spi.LoggerBackend;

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
     * Create the platform logger backend for this plugin.
     * <p>
     * Platform base classes override this to return their native adapter. Called lazily when the
     * kernel starts, so platform-injected logger fields are available by then. Returning
     * {@code null} makes the kernel fall back to the JUL logger backend.
     * </p>
     *
     * @return the logger backend, or {@code null} to use the JUL fallback
     */
    default LoggerBackend createLoggerBackend() {
        return null;
    }

    /**
     * Create the platform console output used for prefixless lines such as the startup banner.
     * <p>
     * Platform base classes override this to return their console sender adapter. Called lazily
     * when the kernel starts. Returning {@code null} makes the banner fall back to the standard
     * logger output.
     * </p>
     *
     * @return the console output, or {@code null} to use the logger fallback
     */
    default ConsoleOutput createConsoleOutput() {
        return null;
    }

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

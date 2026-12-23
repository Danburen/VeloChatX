package cn.nitrowater.waterapi.plugin.bukkit;

import org.bukkit.plugin.java.JavaPlugin;
import cn.nitrowater.waterapi.domain.infra.bukkit.adapter.BukkitCommandRegistrar;
import cn.nitrowater.waterapi.domain.infra.bukkit.adapter.BukkitConsoleOutput;
import cn.nitrowater.waterapi.domain.infra.bukkit.adapter.BukkitLoggerBackend;
import cn.nitrowater.waterapi.domain.kernel.Kernel;
import cn.nitrowater.waterapi.domain.spi.CommandRegistrar;
import cn.nitrowater.waterapi.domain.spi.ConsoleOutput;
import cn.nitrowater.waterapi.domain.spi.LoggerBackend;
import cn.nitrowater.waterapi.plugin.Plugin;

/**
 * Base class for Bukkit/Spigot plugins.
 * <p>
 * Handles Kernel lifecycle and integrates with Bukkit's plugin system.
 * Subclasses only need to implement their business logic.
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 */
public abstract class BukkitPlugin extends JavaPlugin implements Plugin {

    private Kernel kernel;

    @Override
    public void onEnable() {
        this.kernel = new Kernel(this);
        this.kernel.enable();
    }

    @Override
    public void onDisable() {
        if (kernel != null) {
            kernel.disable();
        }
    }

    @Override
    public Kernel getKernel() {
        return kernel;
    }

    /**
     * Create the Bukkit logger backend from the platform plugin logger.
     */
    @Override
    public LoggerBackend createLoggerBackend() {
        return new BukkitLoggerBackend(getLogger());
    }

    /**
     * Create the Bukkit console output from the server console sender.
     */
    @Override
    public ConsoleOutput createConsoleOutput() {
        return new BukkitConsoleOutput(getServer());
    }

    /**
     * Disable this plugin and shut down the Kernel.
     * <p>
     * Invoked by {@link Kernel#disable()} as part of the abort path. The Kernel
     * guards re-entry, so this is safe to call even when triggered from
     * {@link #onDisable()}.
     * </p>
     */
    @Override
    public void disable() {
        if (kernel != null) {
            kernel.disable();
        }
    }

    /**
     * Create a platform-agnostic command registrar backed by Bukkit's
     * {@link org.bukkit.command.CommandMap}.
     *
     * @return a new {@link CommandRegistrar} for this plugin
     */
    public CommandRegistrar createCommandRegistrar() {
        return new BukkitCommandRegistrar(this);
    }

    /**
     * Get a localized plugin message by key.
     *
     * @param key the message key
     * @return the localized message, or the key itself if not found
     */
    public String getPluginMessage(String key) {
        return kernel.getPluginMessageService().getPluginMessage(key);
    }

    /**
     * Get a localized, formatted plugin message by key.
     *
     * @param key  the message key
     * @param args arguments applied with {@link java.text.MessageFormat}
     * @return the formatted message
     */
    public String getPluginMessage(String key, Object... args) {
        return kernel.getPluginMessageService().getPluginMessage(key, args);
    }
}

package cn.nitrowater.waterapi.plugin;

import cn.nitrowater.waterapi.domain.infra.velocity.adapter.VelocityLoggerBackend;
import cn.nitrowater.waterapi.domain.kernel.Kernel;
import cn.nitrowater.waterapi.domain.spi.LoggerBackend;
import org.slf4j.LoggerFactory;

import java.io.File;

/**
 * Base class for Velocity plugins.
 * <p>
 * Handles Kernel lifecycle and provides Velocity-specific utilities.
 * Subclasses only need to implement their business logic.
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 */
public abstract class WaterPlugin implements Plugin {

    private final Kernel kernel;

    /**
     * Create a new WaterPlugin.
     * <p>
     * Only the {@link Kernel} is created here. The kernel must be enabled later, from the
     * platform's enable phase (Velocity: {@code ProxyInitializeEvent}, Bukkit:
     * {@code onEnable}), by calling {@link Kernel#enable()}. Enabling there keeps this
     * plugin's startup output in a single block and matches Velocity's guidance that very
     * little can be done safely during construction.
     * </p>
     */
    protected WaterPlugin() {
        this.kernel = new Kernel(this);
    }

    @Override
    public Kernel getKernel() {
        return kernel;
    }

    @Override
    public File getDataFolder() {
        // Single source of truth: the folder resolved by the Kernel from the plugin jar location.
        return kernel.getPluginContext().getDataFolder();
    }

    /**
     * Create the Velocity logger backend.
     * <p>
     * Subclasses that inject a Velocity {@link org.slf4j.Logger} should override this and return
     * {@code new VelocityLoggerBackend(injectedLogger)}. The default uses SLF4J's logger for this
     * plugin class, which still routes through Velocity's Log4j2 backend.
     * </p>
     */
    @Override
    public LoggerBackend createLoggerBackend() {
        return new VelocityLoggerBackend(LoggerFactory.getLogger(getClass()));
    }
    /**
     * Disable the plugin and shutdown the Kernel.
     */
    @Override
    public void disable() {
        kernel.disable();
    }
}

package cn.nitrowater.waterapi.plugin.bungee;

import cn.nitrowater.waterapi.domain.kernel.Kernel;
import cn.nitrowater.waterapi.plugin.Plugin;

/**
 * Base class for BungeeCord plugins.
 * <p>
 * Mirrors {@code WaterPlugin} on the Velocity side: subclasses call {@code getKernel().enable()}
 * from {@link #onEnable()} and delegate shutdown to {@link #disable()}.
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 */
public abstract class BungeePlugin extends net.md_5.bungee.api.plugin.Plugin implements Plugin {

    private final Kernel kernel;

    protected BungeePlugin() {
        this.kernel = new Kernel(this);
    }

    @Override
    public Kernel getKernel() {
        return kernel;
    }

    /**
     * Disable the plugin and shut down the Kernel.
     */
    @Override
    public void disable() {
        kernel.disable();
    }
}

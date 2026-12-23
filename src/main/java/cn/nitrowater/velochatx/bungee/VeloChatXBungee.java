package cn.nitrowater.velochatx.bungee;

import cn.nitrowater.velochatx.VeloChatXBootstrap;
import cn.nitrowater.velochatx.domain.shared.ServiceFactory;
import cn.nitrowater.waterapi.domain.infra.bungeecord.adapter.BungeeColoredMessageSender;
import cn.nitrowater.waterapi.domain.infra.bungeecord.adapter.BungeeCommandRegistrar;
import cn.nitrowater.waterapi.domain.infra.bungeecord.adapter.BungeePlayerPlatformStrategy;
import cn.nitrowater.waterapi.domain.infra.bungeecord.adapter.BungeeSafePermissionService;
import cn.nitrowater.waterapi.domain.infra.bungeecord.adapter.BungeeSchedulerService;
import cn.nitrowater.waterapi.domain.infra.bungeecord.adapter.BungeeTabListProvider;
import cn.nitrowater.waterapi.domain.infra.bungeecord.adapter.BungeeWProxyServerModel;
import cn.nitrowater.waterapi.domain.kernel.Kernel;
import cn.nitrowater.waterapi.domain.model.UPlayerRegistry;
import cn.nitrowater.waterapi.domain.model.WProxyServer;
import cn.nitrowater.waterapi.domain.shared.common.KernelMessage;
import cn.nitrowater.waterapi.domain.shared.service.SchedulerService;
import cn.nitrowater.waterapi.domain.spi.ColoredMessageSender;
import cn.nitrowater.waterapi.domain.spi.CommandRegistrar;
import cn.nitrowater.waterapi.domain.spi.PermissionService;
import cn.nitrowater.waterapi.domain.spi.PlayerActionService;
import cn.nitrowater.waterapi.domain.spi.TabListProvider;
import cn.nitrowater.waterapi.plugin.bungee.BungeePlugin;
import net.md_5.bungee.api.ProxyServer;

import java.io.File;

/**
 * VeloChatX BungeeCord entry point.
 * <p>Shares the platform-neutral service wiring with the Velocity main class through
 * {@link VeloChatXBootstrap}; only the SPI adapters and proxy event listener differ.</p>
 *
 * @since 2.1.0
 */
public class VeloChatXBungee extends BungeePlugin {

    private ServiceFactory serviceFactory;

    @Override
    public void onEnable() {
        long start = System.currentTimeMillis();
        boolean firstLaunch = !new File(getDataFolder(), "config.yml").exists();
        getKernel().enable();
        if (getKernel().isDisabled()) {
            return;
        }
        init(firstLaunch);
        long elapsed = System.currentTimeMillis() - start;
        getKernel().getMessageLoggerService().auto(
                KernelMessage.SUCCESSFULLY_ENABLE_MESSAGE, elapsed
        );
    }

    @Override
    public void onDisable() {
        if (serviceFactory != null) {
            serviceFactory.close();
        }
        this.disable();
    }

    private void init(boolean firstLaunch) {
        Kernel kernel = getKernel();
        ProxyServer proxy = getProxy();

        BungeePlayerPlatformStrategy strategy = new BungeePlayerPlatformStrategy();
        WProxyServer wProxyServer = new BungeeWProxyServerModel(proxy, strategy);
        PermissionService permissionService = new BungeeSafePermissionService();
        ColoredMessageSender messageSender = new BungeeColoredMessageSender(proxy);
        PlayerActionService actionService = new PlayerActionService(
                messageSender, kernel.getPlaceholderService());
        TabListProvider tabListProvider = new BungeeTabListProvider();
        CommandRegistrar commandRegistrar = new BungeeCommandRegistrar(this, proxy);
        SchedulerService scheduler = new BungeeSchedulerService(
                proxy, this, kernel.getLoggerService());

        VeloChatXBootstrap.Result bootstrap = VeloChatXBootstrap.initialize(
                kernel, this, wProxyServer, permissionService, actionService,
                tabListProvider, commandRegistrar, scheduler, firstLaunch
        );
        this.serviceFactory = bootstrap.serviceFactory();

        proxy.getPluginManager().registerListener(this, new BungeePlayerEventManager(
                new UPlayerRegistry(strategy, wProxyServer),
                bootstrap.eventHandler()
        ));
    }

    public ServiceFactory getServiceFactory() {
        return serviceFactory;
    }
}

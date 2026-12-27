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
import cn.nitrowater.waterapi.utils.render.LegacyTextRenderService;
import cn.nitrowater.waterapi.utils.render.TextRenderService;
import cn.nitrowater.waterapi.plugin.bungee.BungeePlugin;
import net.md_5.bungee.api.ProxyServer;

/**
 * VeloChatX BungeeCord entry point.
 * <p>Shares the platform-neutral service wiring with the Velocity main class through
 * {@link VeloChatXBootstrap}; only the SPI adapters and proxy event listener differ.</p>
 *
 * @since 3.0.0
 */
public class VeloChatXBungee extends BungeePlugin {

    private ServiceFactory serviceFactory;

    @Override
    public void onEnable() {
        long start = System.currentTimeMillis();
        getKernel().enable();
        if (getKernel().isDisabled()) {
            return;
        }
        init();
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

    private void init() {
        Kernel kernel = getKernel();
        ProxyServer proxy = getProxy();

        BungeePlayerPlatformStrategy strategy = new BungeePlayerPlatformStrategy();
        WProxyServer wProxyServer = new BungeeWProxyServerModel(proxy, strategy);
        TextRenderService<String> textRenderService =
                new LegacyTextRenderService(kernel.getPlaceholderService());
        PermissionService permissionService = new BungeeSafePermissionService();
        ColoredMessageSender messageSender = new BungeeColoredMessageSender(proxy, textRenderService);
        PlayerActionService actionService = new PlayerActionService(messageSender);
        TabListProvider tabListProvider = new BungeeTabListProvider(textRenderService);
        CommandRegistrar commandRegistrar = new BungeeCommandRegistrar(this, proxy, textRenderService);
        SchedulerService scheduler = new BungeeSchedulerService(
                proxy, this, kernel.getLoggerService());

        VeloChatXBootstrap.Result bootstrap = VeloChatXBootstrap.initialize(
                kernel, this, wProxyServer, permissionService, actionService,
                tabListProvider, commandRegistrar, scheduler, textRenderService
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

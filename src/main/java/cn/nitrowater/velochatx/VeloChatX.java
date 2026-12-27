package cn.nitrowater.velochatx;

import cn.nitrowater.velochatx.domain.shared.ServiceFactory;
import cn.nitrowater.velochatx.events.PlayerEventManager;
import cn.nitrowater.waterapi.domain.infra.velocity.adapter.SafePermissionService;
import cn.nitrowater.waterapi.domain.infra.velocity.adapter.VelocityColoredMessageSender;
import cn.nitrowater.waterapi.domain.infra.velocity.adapter.VelocityCommandRegistrar;
import cn.nitrowater.waterapi.domain.infra.velocity.adapter.VelocityConsoleOutput;
import cn.nitrowater.waterapi.domain.infra.velocity.adapter.VelocityLoggerBackend;
import cn.nitrowater.waterapi.domain.infra.velocity.adapter.VelocityPlayerPlatformStrategy;
import cn.nitrowater.waterapi.domain.infra.velocity.adapter.VelocitySchedulerService;
import cn.nitrowater.waterapi.domain.infra.velocity.adapter.VelocityTabListProvider;
import cn.nitrowater.waterapi.domain.infra.velocity.adapter.VelocityWProxyServerModel;
import cn.nitrowater.waterapi.domain.kernel.Kernel;
import cn.nitrowater.waterapi.domain.model.UPlayerRegistry;
import cn.nitrowater.waterapi.domain.model.WProxyServer;
import cn.nitrowater.waterapi.domain.shared.common.KernelMessage;
import cn.nitrowater.waterapi.domain.shared.service.SchedulerService;
import cn.nitrowater.waterapi.domain.spi.ColoredMessageSender;
import cn.nitrowater.waterapi.domain.spi.CommandRegistrar;
import cn.nitrowater.waterapi.domain.spi.ConsoleOutput;
import cn.nitrowater.waterapi.domain.spi.PermissionService;
import cn.nitrowater.waterapi.domain.spi.LoggerBackend;
import cn.nitrowater.waterapi.domain.spi.PlayerActionService;
import cn.nitrowater.waterapi.domain.spi.TabListProvider;
import cn.nitrowater.waterapi.domain.placeholder.ExternalPlaceholderResolver;
import cn.nitrowater.waterapi.hock.MiniPlaceholdersHook;
import cn.nitrowater.waterapi.utils.render.ComponentTextRenderService;
import cn.nitrowater.waterapi.utils.render.TextRenderService;
import cn.nitrowater.waterapi.plugin.WaterPlugin;
import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent;
import com.velocitypowered.api.plugin.Dependency;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.proxy.ProxyServer;
import net.kyori.adventure.text.Component;
import org.slf4j.Logger;

/**
 * VeloChatX main plugin class.
 * <p>
 * A Velocity chat plugin providing cross-server messaging,
 * mentions, and chat formatting.
 * </p>
 *
 * @author Danburen
 * @since 2.0.0
 */
@Plugin(
        id = "velochatx",
        name = "VeloChatX",
        authors = "Danburen",
        version = "3.0.0",
        description = "A modern real-time chat plugin for Minecraft Velocity/Bungeecord servers, built to be lightweight, fast, and extensible.",
        url = "https://github.com/Danburen/VeloChatX",
        dependencies = {
                @Dependency(id = "miniplaceholders", optional = true)
        })
public class VeloChatX extends WaterPlugin {

    private final Metrics.Factory metricsFactory;
    private final ProxyServer proxyServer;
    private final Logger logger;
    private ServiceFactory serviceFactory;

    @Inject
    public VeloChatX(ProxyServer server, Metrics.Factory metricsFactory, Logger logger) {
        super();
        this.metricsFactory = metricsFactory;
        this.proxyServer = server;
        this.logger = logger;
    }

    @Override
    public LoggerBackend createLoggerBackend() {
        return new VelocityLoggerBackend(logger);
    }

    @Override
    public ConsoleOutput createConsoleOutput() {
        return new VelocityConsoleOutput(proxyServer);
    }

    @Subscribe
    public void onProxyInitialization(ProxyInitializeEvent event) {
        long start = System.currentTimeMillis();
        // Enable the kernel in init so all startup output stays in one contiguous block.
        getKernel().enable();
        // The kernel already validated config and disabled itself when `enable: false`.
        if (getKernel().isDisabled()) {
            return;
        }
        // Initialize services
        init();
        long elapsed = System.currentTimeMillis() - start;
        // Localized enable message (i18n); renders from default/{locale}.properties.
        getKernel().getMessageLoggerService().auto(
                KernelMessage.SUCCESSFULLY_ENABLE_MESSAGE, elapsed
        );
        // Metrics
        metricsFactory.make(this, 23273);
    }

    @Subscribe
    public void onProxyShutdown(ProxyShutdownEvent event) {
        if (serviceFactory != null) {
            serviceFactory.close();
        }
        this.disable();
    }

    private void init() {
        Kernel kernel = getKernel();
        VelocityPlayerPlatformStrategy strategy = new VelocityPlayerPlatformStrategy();
        WProxyServer wProxyServer = new VelocityWProxyServerModel(proxyServer, strategy);
        // Create Velocity SPI implementations
        MiniPlaceholdersHook miniPlaceholders = MiniPlaceholdersHook.createIfAvailable(
                id -> proxyServer.getPluginManager().getPlugin(id).isPresent(),
                kernel.getLoggerService());
        ExternalPlaceholderResolver externalPlaceholders =
                miniPlaceholders == null ? null : miniPlaceholders.getResolver();
        TextRenderService<Component> textRenderService = new ComponentTextRenderService(
                kernel.getPlaceholderService(), externalPlaceholders);
        PermissionService permissionService = new SafePermissionService();
        ColoredMessageSender messageSender = new VelocityColoredMessageSender(proxyServer, textRenderService);
        PlayerActionService actionService = new PlayerActionService(messageSender);
        TabListProvider tabListProvider = new VelocityTabListProvider(proxyServer, textRenderService);
        CommandRegistrar commandRegistrar = new VelocityCommandRegistrar(proxyServer, textRenderService);
        SchedulerService scheduler = new VelocitySchedulerService(
                proxyServer, this, kernel.getLoggerService());

        VeloChatXBootstrap.Result bootstrap = VeloChatXBootstrap.initialize(
                kernel, this, wProxyServer, permissionService, actionService,
                tabListProvider, commandRegistrar, scheduler, textRenderService
        );
        this.serviceFactory = bootstrap.serviceFactory();

        PlayerEventManager playerEventManager = new PlayerEventManager(
                new UPlayerRegistry(strategy, wProxyServer),
                bootstrap.eventHandler()
        );
        proxyServer.getEventManager().register(this, playerEventManager);
    }

    /**
     * Get the service factory.
     *
     * @return the service factory
     */
    public ServiceFactory getServiceFactory() {
        return serviceFactory;
    }
}

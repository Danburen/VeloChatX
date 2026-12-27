package cn.nitrowater.velochatx;

import cn.nitrowater.velochatx.commands.ControlCommandHandler;
import cn.nitrowater.velochatx.commands.MentionCommandHandler;
import cn.nitrowater.velochatx.commands.MsgCommandHandler;
import cn.nitrowater.velochatx.domain.event.handler.VCXEventHandler;
import cn.nitrowater.velochatx.domain.shared.ServiceFactory;
import cn.nitrowater.velochatx.domain.shared.VeloChatXPermissions;
import cn.nitrowater.waterapi.domain.command.CommandManager;
import cn.nitrowater.waterapi.domain.kernel.Kernel;
import cn.nitrowater.waterapi.domain.model.WProxyServer;
import cn.nitrowater.waterapi.domain.shared.service.SchedulerService;
import cn.nitrowater.waterapi.domain.spi.CommandRegistrar;
import cn.nitrowater.waterapi.domain.spi.PermissionService;
import cn.nitrowater.waterapi.domain.spi.PlayerActionService;
import cn.nitrowater.waterapi.domain.spi.TabListProvider;
import cn.nitrowater.waterapi.utils.render.TextRenderService;

import java.util.List;

/**
 * Platform-neutral VeloChatX startup sequence shared by the Velocity and BungeeCord entry
 * points. Platform mains create their SPI adapters and event listener, then delegate the
 * service wiring and command registration here.
 *
 * @since 3.0.0
 */
public final class VeloChatXBootstrap {

    public record Result(ServiceFactory serviceFactory, VCXEventHandler eventHandler) {
    }

    private VeloChatXBootstrap() {
    }

    public static Result initialize(Kernel kernel, Object pluginInstance,
                                    WProxyServer wProxyServer,
                                    PermissionService permissionService,
                                    PlayerActionService actionService,
                                    TabListProvider tabListProvider,
                                    CommandRegistrar commandRegistrar,
                                    SchedulerService scheduler,
                                    TextRenderService<?> textRenderService) {
        ServiceFactory serviceFactory = new ServiceFactory(
                kernel, pluginInstance, wProxyServer, permissionService,
                actionService, tabListProvider, commandRegistrar, scheduler, textRenderService
        );
        serviceFactory.init();
        serviceFactory.getDiagnosticsService().reportFirstLaunchGuide();
        // One-shot startup self-check: report loaded servers / channels / broadcasts.
        serviceFactory.getDiagnosticsService().reportLoadSummary();
        // Skip on the very first launch so the setup guide stands alone.
        if (!kernel.isFirstLaunch()) {
            serviceFactory.getDiagnosticsService().reportBindingProblems();
        }
        serviceFactory.start();

        VCXEventHandler eventHandler = new VCXEventHandler(
                serviceFactory.getChatService(),
                actionService,
                kernel.getMessageService(),
                serviceFactory.getChannelService(),
                serviceFactory.getPlayerService(),
                kernel.getMessageLoggerService(),
                wProxyServer,
                serviceFactory.getServerService(),
                serviceFactory.getBroadcastService(),
                serviceFactory.getTabListService(),
                scheduler
        );
        registerCommands(kernel, serviceFactory);
        // Report config content problems (missing keys) with an update hint
        kernel.checkConfigContent();
        // Check for updates
        kernel.checkUpdate();
        return new Result(serviceFactory, eventHandler);
    }
    private static void registerCommands(Kernel kernel, ServiceFactory serviceFactory) {
        CommandManager commands = kernel.initCommandManager(
                serviceFactory.getCommandRegistrar(),
                "velochatx",
                List.of("vcx", "chatx", "vc"),
                VeloChatXPermissions.ADMIN
        );

        ControlCommandHandler controlHandler = new ControlCommandHandler(serviceFactory);
        commands.registerTree(
                controlHandler.buildTree(),
                List.of("vcx", "chatx", "vc")
        );

        commands.register("mention",
                new MentionCommandHandler(serviceFactory),
                VeloChatXPermissions.playerNodes("mention"),
                List.of("mention", "men", "at")
        );

        commands.register("vcmsg",
                new MsgCommandHandler(serviceFactory),
                VeloChatXPermissions.playerNodes("vcmsg"),
                List.of("vcmsg", "vctell")
        );

        kernel.getLoggerService().debug(
                "VeloChatX commands ready. Grant per-command permission nodes or the group "
                        + "nodes velochatx.admin / velochatx.player through a proxy permission "
                        + "plugin such as LuckPerms.");
    }
}

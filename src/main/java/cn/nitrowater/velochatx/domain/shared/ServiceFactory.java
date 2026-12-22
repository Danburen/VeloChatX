package cn.nitrowater.velochatx.domain.shared;

import cn.nitrowater.velochatx.domain.broadcast.BroadcastServiceImpl;
import cn.nitrowater.velochatx.domain.channel.ChannelServiceImpl;
import cn.nitrowater.velochatx.domain.chat.ChatServiceImpl;
import cn.nitrowater.velochatx.domain.player.PlayerService;
import cn.nitrowater.velochatx.domain.player.PlayerServiceImpl;
import cn.nitrowater.velochatx.domain.player.infra.PlayerBanMapper;
import cn.nitrowater.velochatx.domain.player.infra.PlayerBlockedMapper;
import cn.nitrowater.velochatx.domain.player.infra.PlayerMapper;
import cn.nitrowater.velochatx.domain.player.infra.PlayerStatusMapper;
import cn.nitrowater.velochatx.domain.remote.RemoteClient;
import cn.nitrowater.velochatx.domain.remote.RemoteModule;
import cn.nitrowater.velochatx.domain.remote.credential.RemoteCredentialService;
import cn.nitrowater.velochatx.domain.server.ServerServiceImpl;
import cn.nitrowater.velochatx.domain.tablist.TabListServiceImpl;
import cn.nitrowater.velochatx.mapper.migration.V001__CreatePlayerTables;
import cn.nitrowater.velochatx.mapper.migration.V002__CreateIgnoreRejectTables;
import cn.nitrowater.velochatx.mapper.migration.V003__CreateRemoteTables;
import cn.nitrowater.velochatx.migration.BroadcastEntryConfigMigration;
import cn.nitrowater.velochatx.migration.ServerBindingConfigMigration;
import cn.nitrowater.waterapi.domain.infra.io.database.Database;
import cn.nitrowater.waterapi.domain.infra.io.database.H2DataBase;
import cn.nitrowater.waterapi.domain.infra.io.database.migration.MigrationManager;
import cn.nitrowater.waterapi.domain.infra.io.file.FileExtension;
import cn.nitrowater.waterapi.domain.infra.velocity.adapter.VelocityColoredMessageSender;
import cn.nitrowater.waterapi.domain.infra.velocity.adapter.VelocitySchedulerService;
import cn.nitrowater.waterapi.domain.kernel.ConfigLoader;
import cn.nitrowater.waterapi.domain.kernel.Kernel;
import cn.nitrowater.waterapi.domain.kernel.LocaleConfig;
import cn.nitrowater.waterapi.domain.kernel.application.KernelConfigUpdateEvent;
import cn.nitrowater.waterapi.domain.logger.LoggerService;
import cn.nitrowater.waterapi.domain.logger.MessageLoggerService;
import cn.nitrowater.waterapi.domain.model.WProxyServer;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholderService;
import cn.nitrowater.waterapi.domain.shared.config.Config;
import cn.nitrowater.waterapi.domain.shared.service.SchedulerService;
import cn.nitrowater.waterapi.domain.spi.CommandRegistrar;
import cn.nitrowater.waterapi.domain.spi.PermissionService;
import cn.nitrowater.waterapi.domain.spi.PlayerActionService;
import cn.nitrowater.waterapi.domain.spi.TabListProvider;
import lombok.Getter;

import java.io.File;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Composition root that wires all domain services and drives their initialization and
 * shutdown order.
 * <p>
 * Each service owns its internal assembly and initialization. This factory creates the
 * objects with their constructor-injected dependencies, registers their config
 * schemas/listeners, then drives lifecycle phases over ordered capability lists:
 * {@link Initializable} for one-shot preparation, {@link Startable} for repeatable
 * running state, and {@link AutoCloseable} for final resource cleanup. Components
 * without a phase simply do not implement that capability.
 * </p>
 */
@Getter
public class ServiceFactory {

    private final Kernel kernel;
    private final SchedulerService scheduler;
    private final Database database;
    private final WProxyServer wProxyServer;
    private final LoggerService loggerService;

    private final ServerServiceImpl serverService;
    private final ChannelServiceImpl channelService;
    private final PlayerService playerService;
    private final TabListServiceImpl tabListService;
    private final BroadcastServiceImpl broadcastService;
    private final ChatServiceImpl chatService;
    private final CommandRegistrar commandRegistrar;
    private final CommandHelper commandHelper;
    private final DiagnosticsService diagnosticsService;
    private final VeloChatXOperations operations;
    private final RemoteModule remoteModule;

    /**
     * Ordered lifecycle capability lists. Order is part of the contract:
     * servers before channels before remote monitoring; start forward and stop in reverse.
     */
    private final List<Initializable> initializables;
    private final List<Startable> startables;
    private final List<AutoCloseable> closeables;

    @Getter
    private final PlayerActionService playerActionService;

    public ServiceFactory(Kernel kernel,
                          Object pluginInstance,
                          WProxyServer wProxyServer,
                          PermissionService permissionService,
                          PlayerActionService actionService,
                          TabListProvider tabListProvider,
                          CommandRegistrar commandRegistrar) {
        this.kernel = kernel;
        this.wProxyServer = wProxyServer;
        // Extract services from kernel
        PlaceholderService placeholderService = kernel.getPlaceholderService();
        MessageLoggerService messageLoggerService = kernel.getMessageLoggerService();
        LoggerService loggerService = kernel.getLoggerService();
        this.loggerService = loggerService;
        // Load configs from kernel
        Config mainConfig = new Config(kernel.getPluginConfigService().getConfigData());
        File dataFolder = kernel.getPluginContext().getDataFolder();
        // Self-loaded config files.
        ConfigLoader yamlConfigLoader = kernel.getConfigLoader(FileExtension.YML);
        LocaleConfig localeConfig = kernel.getPluginConfigService().getLocaleConfig();
        // Infrastructure
        this.scheduler = new VelocitySchedulerService(wProxyServer.toNative(), pluginInstance, loggerService);
        this.database = initDatabase(dataFolder.getAbsolutePath(), loggerService);
        this.kernel.getConfigManager().registerMigrations("config", List.of(
                new ServerBindingConfigMigration())
        );
        this.kernel.getConfigManager().registerMigrations("broadcast", List.of(
                new BroadcastEntryConfigMigration())
        );
        // Domain services. Constructors only capture dependencies; init() loads state.
        this.serverService = new ServerServiceImpl(mainConfig, wProxyServer);
        this.channelService = new ChannelServiceImpl(mainConfig, serverService);

        PlayerMapper playerMapper = new PlayerMapper(database);
        PlayerStatusMapper statusMapper = new PlayerStatusMapper(database);
        PlayerBlockedMapper blockedMapper = new PlayerBlockedMapper(database);
        PlayerBanMapper banMapper = new PlayerBanMapper(database);
        PlayerServiceImpl playerServiceImpl = new PlayerServiceImpl(
                permissionService, playerMapper, statusMapper, blockedMapper, banMapper, scheduler);
        this.playerService = playerServiceImpl;

        this.playerActionService = new PlayerActionService(
                new VelocityColoredMessageSender(wProxyServer.toNative()), placeholderService);

        this.tabListService = new TabListServiceImpl(mainConfig, wProxyServer, placeholderService, tabListProvider,
                scheduler, loggerService);

        this.broadcastService = new BroadcastServiceImpl(
                yamlConfigLoader, localeConfig, serverService, channelService, wProxyServer,
                placeholderService, actionService, scheduler, loggerService);

// Register custom config schemas before Kernel#checkConfigContent().
        this.kernel.getConfigManager().registerSchemas(
                Stream.of(
                                channelService.schemas(),
                                broadcastService.schemas(),
                                serverService.schemas()
                        )
                        .filter(Objects::nonNull)
                        .flatMap(Collection::stream)
                        .toList()
        );

        this.chatService = new ChatServiceImpl(mainConfig, placeholderService, messageLoggerService);

        this.commandRegistrar = commandRegistrar;
        this.commandHelper = new CommandHelper(
                kernel.getMessageService(),
                placeholderService,
                wProxyServer,
                kernel.getLocale()
        );
        this.diagnosticsService = new DiagnosticsService(
                serverService,
                channelService,
                broadcastService,
                kernel
        );

        this.operations = new VeloChatXOperations(diagnosticsService, channelService);
        String pluginVersion = kernel.getPluginContext().getMeta().getVersion();
        com.velocitypowered.api.proxy.ProxyServer nativeProxy = wProxyServer.toNative();
        var nativeVersion = nativeProxy.getVersion();
        String proxyVersion = formatProxyVersion(
                nativeVersion == null ? null : nativeVersion.getName(),
                nativeVersion == null ? null : nativeVersion.getVersion());

// RemoteModule wires its own internals: credentials, outbox, command channel, transport, client.
        this.remoteModule = new RemoteModule(
                database,
                dataFolder,
                mainConfig,
                loggerService,
                () -> wProxyServer.getAllOnlinePlayers().size(),
                template -> kernel.getMessageService().getMessage(template, kernel.getLocale().getLanguage()),
                pluginVersion,
                proxyVersion
        );

        placeholderService.registerContributors(
                serverService,
                channelService,
                playerService
        );

        kernel.registerListeners(
                KernelConfigUpdateEvent.class,
                serverService, chatService, channelService, tabListService, broadcastService, remoteModule
        );

        kernel.registerConfigServices(broadcastService);

// Reload hook: restart schedulers so interval changes apply, then re-check binding problems.
        kernel.registerReloadHook(() -> {
            restartSchedulers();
            diagnosticsService.reportBindingProblems();
        });

        this.initializables = List.of(
                serverService,
                channelService,
                chatService,
                broadcastService,
                remoteModule
        );
        this.startables = List.of(
                playerServiceImpl,
                broadcastService,
                tabListService,
                remoteModule
        );
        this.closeables = List.of(
                remoteModule
        );
    }

    /**
     * Prepare every service: load configuration/data and create resources.
     * Must run before {@link #start()} and before {@code Kernel#checkConfigContent()}.
     * <p>
     * Order matters: the server registry must be loaded before channels resolve servers,
     * and remote monitoring is initialized last so its commands see loaded domain services.
     * </p>
     */
    public void init() {
        for (Initializable component : initializables) {
            component.init();
        }
    }

    /**
     * Start every service's runtime work (schedulers, consumers, remote loops) in list order.
     */
    public void start() {
        for (Startable component : startables) {
            component.start();
        }
    }

    /**
     * Stop every service's runtime work in reverse start order, then cancel leftover tasks.
     */
    public void stop() {
        for (int i = startables.size() - 1; i >= 0; i--) {
            startables.get(i).stop();
        }
        scheduler.cancelAll();
    }

    /**
     * Reload hook: broadcast / tab-list intervals are captured when their tasks are
     * registered, so a config reload alone does not reschedule them. Remote config
     * changes take effect on the next heartbeat/status tick.
     */
    private void restartSchedulers() {
        stop();
        start();
    }

    public void close() {
        stop();
// Close in reverse order; log failures and continue closing the rest.
        for (int i = closeables.size() - 1; i >= 0; i--) {
            try {
                closeables.get(i).close();
            } catch (Exception e) {
                loggerService.warning("Failed to close service: " + e.getMessage());
            }
        }
// RemoteModule closes first (flushing the outbox) so H2 is still open.
        database.close();
    }

    public RemoteCredentialService getRemoteCredentialService() {
        return remoteModule.credentialService();
    }

    public RemoteClient getRemoteClient() {
        return remoteModule.client();
    }

    /**
     * Build a short, readable proxy version such as {@code Velocity 3.4.0} instead of the
     * {@code ProxyVersion{...}} record {@code toString()}, which overruns the 64-char wire limit.
     *
     * @param name    proxy name (e.g. {@code Velocity}), may be {@code null}/blank
     * @param version proxy version string, may be {@code null}/blank
     * @return compact version label, never blank
     */
    static String formatProxyVersion(String name, String version) {
        String trimmedName = name == null ? "" : name.trim();
        String trimmedVersion = version == null ? "" : version.trim();
        if (trimmedName.isEmpty()) {
            return trimmedVersion.isEmpty() ? "unknown" : trimmedVersion;
        }
        if (trimmedVersion.isEmpty()) {
            return trimmedName;
        }
        if (trimmedVersion.equalsIgnoreCase(trimmedName)
                || trimmedVersion.regionMatches(true, 0, trimmedName + " ", 0, trimmedName.length() + 1)) {
            return trimmedVersion;
        }
        return trimmedName + " " + trimmedVersion;
    }

    private Database initDatabase(String dataFolderPath, LoggerService loggerService) {
        Database db = new H2DataBase(
                new File(dataFolderPath, "data.db")
        );

        MigrationManager migrationManager = new MigrationManager(db,
                List.of(
                        new V001__CreatePlayerTables(),
                        new V002__CreateIgnoreRejectTables(),
                        new V003__CreateRemoteTables()
                ),
                loggerService
        );

        migrationManager.migrate();

        return db;
    }

    /**
     * Reload {@code broadcast.yml} from disk and refresh the broadcast service.
     */
    public void reloadBroadcast() throws java.io.IOException {
        kernel.reloadConfigService("broadcast");
    }

    /**
     * Reload every configuration source managed by the kernel
     * (main config, broadcast, messages).
     *
     * @throws java.io.IOException if a config file cannot be reloaded
     */
    public void reloadAll() throws java.io.IOException {
        kernel.reloadConfigServices();
    }
}

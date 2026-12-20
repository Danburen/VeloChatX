package cn.nitrowater.velochatx.domain.shared;

import cn.nitrowater.velochatx.domain.player.PlayerService;
import cn.nitrowater.velochatx.domain.player.PlayerServiceImpl;
import cn.nitrowater.velochatx.domain.remote.*;
import cn.nitrowater.waterapi.domain.spi.CommandRegistrar;
import cn.nitrowater.waterapi.domain.spi.PermissionService;
import cn.nitrowater.waterapi.domain.spi.PlayerActionService;
import cn.nitrowater.waterapi.domain.spi.TabListProvider;
import lombok.Getter;
import cn.nitrowater.velochatx.domain.broadcast.BroadcastEntryConfigMigration;
import cn.nitrowater.velochatx.domain.broadcast.BroadcastService;
import cn.nitrowater.velochatx.domain.broadcast.BroadcastServiceImpl;
import cn.nitrowater.velochatx.domain.channel.ChannelService;
import com.google.gson.JsonObject;
import org.nitrowater.velochatx.domain.remote.*;
import cn.nitrowater.velochatx.domain.channel.ChannelServiceImpl;
import cn.nitrowater.velochatx.domain.chat.ChatService;
import cn.nitrowater.velochatx.domain.chat.ChatServiceImpl;
import org.nitrowater.velochatx.domain.player.*;
import cn.nitrowater.velochatx.domain.player.infra.PlayerBlockedMapper;
import cn.nitrowater.velochatx.domain.player.infra.PlayerMapper;
import cn.nitrowater.velochatx.domain.player.infra.PlayerStatusMapper;
import cn.nitrowater.velochatx.domain.server.ServerService;
import cn.nitrowater.velochatx.domain.server.ServerServiceImpl;
import cn.nitrowater.velochatx.domain.tablist.TabListService;
import cn.nitrowater.velochatx.domain.tablist.TabListServiceImpl;
import cn.nitrowater.velochatx.mapper.migration.V001__CreatePlayerTables;
import cn.nitrowater.velochatx.mapper.migration.V002__CreateIgnoreRejectTables;
import cn.nitrowater.velochatx.mapper.migration.V003__CreateRemoteTables;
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

import java.io.File;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Factory that wires and initializes all domain services.
 * <p>
 * Centralizes dependency injection and service lifecycle management.
 * Reads configuration and services from the WaterAPI kernel, registers
 * placeholder contributors and config-reload listeners.
 * </p>
 */
@Getter
public class ServiceFactory {

    private final Kernel kernel;
    private final SchedulerService scheduler;
    private final Database database;
    private final WProxyServer wProxyServer;

    private final ServerService serverService;
    private final ChannelService channelService;
    private final PlayerService playerService;
    private final TabListService tabListService;
    private final BroadcastService broadcastService;
    private final ChatService chatService;
    private final CommandRegistrar commandRegistrar;
    private final CommandHelper commandHelper;
    private final DiagnosticsService diagnosticsService;
    private final RemoteCredentialService remoteCredentialService;
    private final RemoteClient remoteClient;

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
        // Domain services
        this.serverService = new ServerServiceImpl(mainConfig, wProxyServer);
        this.channelService = new ChannelServiceImpl(mainConfig, serverService);

        PlayerMapper playerMapper = new PlayerMapper(database);
        PlayerStatusMapper statusMapper = new PlayerStatusMapper(database);
        PlayerBlockedMapper blockedMapper = new PlayerBlockedMapper(database);
        this.playerService = new PlayerServiceImpl(permissionService, playerMapper, statusMapper, blockedMapper);

        this.playerActionService = new PlayerActionService(
                new VelocityColoredMessageSender(wProxyServer.toNative()), placeholderService);

        this.tabListService = new TabListServiceImpl(mainConfig, wProxyServer, placeholderService, tabListProvider,
                scheduler, loggerService);

        this.broadcastService = new BroadcastServiceImpl(
                yamlConfigLoader, localeConfig, serverService, channelService, wProxyServer,
                placeholderService, actionService, scheduler, loggerService);
        RemoteConfigService remoteConfigService =
                new RemoteConfigServiceImpl(yamlConfigLoader, localeConfig, loggerService);
        // Register the services' user-owned config collections (also whitelists them from config
        // diffs / self-update). Must run before Kernel#checkConfigContent().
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

        // Remote monitoring: credential + instance UUID in H2, AES-GCM keystore in the data
        // folder, durable result outbox, and an explicitly whitelisted RPC surface.
        RemoteSecretCodec secretCodec;
        try {
            secretCodec = new RemoteSecretCodec(dataFolder);
        } catch (Exception e) {
            loggerService.warning("Remote keystore unavailable; stored credentials cannot be decrypted: "
                    + e.getMessage());
            byte[] fallback = new byte[32];
            new java.security.SecureRandom().nextBytes(fallback);
            try {
                secretCodec = new RemoteSecretCodec(fallback);
            } catch (java.security.GeneralSecurityException impossible) {
                throw new IllegalStateException("AES unavailable", impossible);
            }
        }
        this.remoteCredentialService = new RemoteCredentialService(
                mainConfig, remoteConfigService, new RemoteCredentialRepository(database), secretCodec);
        RemoteEventQueue remoteOutbox = new RemoteEventQueue(database);
        RpcRegistry remoteRpc = new RpcRegistry(new RemoteRpcActions(
                diagnosticsService, wProxyServer, actionService, scheduler, () -> {
                    try {
                        reloadAll();
                    } catch (java.io.IOException e) {
                        loggerService.warning("Remote reload failed: " + e.getMessage());
                    }
                }));
        Supplier<JsonObject> statusSupplier = () -> {
            StatusSnapshot snapshot = diagnosticsService.snapshot();
            JsonObject data = RemoteJson.object();
            data.addProperty("onlinePlayers", wProxyServer.getAllOnlinePlayers().size());
            data.addProperty("servers", snapshot.getServerOnline());
            data.addProperty("declaredServers", snapshot.getServerBound());
            data.addProperty("channels", snapshot.getChannelCount());
            data.addProperty("broadcasts", snapshot.getBroadcastMessageTotal());
            return data;
        };
        String pluginVersion = kernel.getPluginContext().getMeta().getVersion();
        com.velocitypowered.api.proxy.ProxyServer nativeProxy = wProxyServer.toNative();
        String proxyVersion = String.valueOf(nativeProxy.getVersion());
        this.remoteClient = new RemoteClient(
                remoteCredentialService,
                new JdkRemoteTransport(remoteCredentialService.endpoint(),
                        remoteCredentialService::apiKey, remoteCredentialService.tlsVerify()),
                remoteOutbox, remoteRpc, loggerService, statusSupplier, pluginVersion, proxyVersion,
                template -> kernel.getMessageService().getMessage(template, kernel.getLocale().getLanguage()));

        placeholderService.registerContributors(
                serverService,
                channelService,
                playerService
        );

        kernel.registerListeners(
                KernelConfigUpdateEvent.class,
                serverService, chatService, channelService, tabListService, broadcastService
        );

        kernel.registerConfigServices(broadcastService, remoteConfigService);

        // Full reload (/<cmd> reload) re-reads configs; restart schedulers so interval
        // changes (broadcast / tab-list) take effect without a restart, and re-run the binding
        // check so a fixed config stops reporting old problems.
        kernel.registerReloadHook(() -> {
            restartSchedulers();
            diagnosticsService.reportBindingProblems();
        });
    }

    public void startSchedulers() {
        broadcastService.startScheduler();
        tabListService.startConsumer();
        remoteClient.start();
    }

    public void stopSchedulers() {
        // Remote goes first: stop SSE / heartbeat before other scheduled work is cancelled.
        remoteClient.pause();
        broadcastService.stopScheduler();
        tabListService.stopConsumer();
        scheduler.cancelAll();
    }

    /**
     * Reload hook: broadcast / tab-list intervals are captured when their tasks are
     * registered, so a config reload alone does not reschedule them. Remote config
     * changes take effect on the next heartbeat/status tick.
     */
    private void restartSchedulers() {
        stopSchedulers();
        startSchedulers();
    }

    public void close() {
        stopSchedulers();
        remoteClient.stop(); // flush the outbox before H2 is closed
        database.close();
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

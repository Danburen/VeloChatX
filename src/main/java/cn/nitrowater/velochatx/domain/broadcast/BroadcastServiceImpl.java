package cn.nitrowater.velochatx.domain.broadcast;

import cn.nitrowater.velochatx.domain.channel.Channel;
import cn.nitrowater.velochatx.domain.channel.ChannelService;
import cn.nitrowater.velochatx.domain.server.ServerService;
import cn.nitrowater.velochatx.domain.shared.Initializable;
import cn.nitrowater.velochatx.domain.shared.Startable;
import cn.nitrowater.waterapi.domain.config.schema.KeyItemSchema;
import cn.nitrowater.waterapi.domain.config.schema.RegisteredSchema;
import cn.nitrowater.waterapi.domain.config.schema.SchemaDefaults;
import cn.nitrowater.waterapi.domain.kernel.ConfigLoader;
import cn.nitrowater.waterapi.domain.kernel.LocaleConfig;
import cn.nitrowater.waterapi.domain.kernel.application.KernelConfigUpdateEvent;
import cn.nitrowater.waterapi.domain.logger.LoggerService;
import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.model.UServer;
import cn.nitrowater.waterapi.domain.model.WProxyServer;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholderContext;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholderService;
import cn.nitrowater.waterapi.domain.shared.config.Config;
import cn.nitrowater.waterapi.domain.shared.config.ConfigData;
import cn.nitrowater.waterapi.domain.shared.config.FileConfigData;
import cn.nitrowater.waterapi.domain.shared.service.SchedulerService;
import cn.nitrowater.waterapi.domain.spi.PlayerActionService;
import cn.nitrowater.waterapi.utils.render.TextRenderRequest;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * Implementation of {@link BroadcastService}.
 * <p>
 * This service manages broadcast messages using {@link BroadcastModel}.
 * It reads configuration from {@code broadcast.yml}.
 * </p>
 *
 * @author Danburen
 * @since 2.1.0
 */
public class BroadcastServiceImpl implements BroadcastService, Initializable, Startable {

    /**
     * broadcast.yml {@code locale.broadcast-list}. Each locale broadcast must carry a message
     * list; {@code enable}, {@code prefix} and the server/channel lists are optional.
     */
    private static final RegisteredSchema SCHEMA = new RegisteredSchema(
            BroadcastConfigKey.LOCALE_BROADCAST_LIST,
            KeyItemSchema.builder()
                    .required("message-list", List.of())
                    .optional("enable", false)
                    .optional("prefix", "")
                    .optional("channel-list", List.of())
                    .optional("server-list", List.of())
                    .build());
    private final ServerService serverService;
    private final ChannelService channelService;
    private final WProxyServer wProxyServer;
    private final PlaceholderService placeholderService;
    private final PlayerActionService actionService;
    private final SchedulerService scheduler;
    private final LoggerService loggerService;
    /**
     * Loads/reloads {@code broadcast.yml} (extract-on-first-run + read).
     */
    private final ConfigLoader configLoader;
    /**
     * Language chain used to locate the shipped default broadcast.yml.
     */
    private final LocaleConfig localeConfig;
    /**
     * Declared defaults of {@link #SCHEMA}, used as the runtime fallback for omitted keys.
     */
    private final SchemaDefaults localeDefaults = new SchemaDefaults(SCHEMA.schema().defaults());
    private final List<BroadcastModel> localeBroadcasts = new ArrayList<>();
    private final Map<String, List<BroadcastModel>> serverBroadcasts = new ConcurrentHashMap<>();
    private volatile Config broadcastConfig;
    private volatile BroadcastModel globalBroadcast;
    private volatile SchedulerService.TaskHandle broadcastTaskHandle;
    private volatile boolean started;

    public BroadcastServiceImpl(ConfigLoader configLoader, LocaleConfig localeConfig, ServerService serverService,
                                ChannelService channelService, WProxyServer wProxyServer,
                                PlaceholderService placeholderService, PlayerActionService actionService,
                                SchedulerService scheduler, LoggerService loggerService) {
        this.configLoader = configLoader;
        this.localeConfig = localeConfig;
        this.serverService = serverService;
        this.channelService = channelService;
        this.wProxyServer = wProxyServer;
        this.placeholderService = placeholderService;
        this.actionService = actionService;
        this.scheduler = scheduler;
        this.loggerService = loggerService;
    }

    /**
     * Empty fallback config so a missing/broken file degrades to defaults instead of throwing.
     */
    private static Config emptyConfig() {
        return new Config(new FileConfigData(new HashMap<>()));
    }

    /**
     * Load {@code broadcast.yml} and build the broadcast models.
     */
    @Override
    public void init() {
        this.broadcastConfig = loadBroadcastConfig();
        loadBroadcasts();
    }

    /**
     * Start the timed broadcast task (when enabled by config).
     */
    @Override
    public void start() {
        started = true;
        startScheduler();
    }

    /**
     * Stop the timed broadcast task; {@link #start()} can schedule it again.
     */
    @Override
    public void stop() {
        started = false;
        stopScheduler();
    }

    @Override
    public List<RegisteredSchema> schemas() {
        return List.of(SCHEMA);
    }

    @Override
    public Config getConfig() {
        return broadcastConfig;
    }

    @Override
    public ConfigData getConfigData() {
        return broadcastConfig.getConfigData();
    }

    @Override
    public String getConfigBaseName() {
        return "broadcast";
    }

    /**
     * Re-read {@code broadcast.yml} from disk, refresh all broadcast models and, when the
     * service is running, reschedule the timed broadcast with the new interval / enable flags.
     */
    @Override
    public void reload() {
        boolean reschedule = started;
        if (reschedule) {
            stopScheduler();
        }
        updateConfig(loadBroadcastConfig());
        if (reschedule) {
            startScheduler();
        }
    }

    /**
     * Read {@code broadcast.yml}, creating it from the shipped default on first run.
     * <p>Falls back to an empty config so a missing/broken file degrades to defaults
     * instead of throwing.</p>
     */
    private Config loadBroadcastConfig() {
        if (configLoader == null || localeConfig == null) {
            loggerService.warning("Broadcast config loader unavailable, using defaults.");
            return emptyConfig();
        }
        try {
            return new Config(configLoader.loadOrCreate("broadcast", localeConfig.getLanguageChain()));
        } catch (IOException e) {
            loggerService.warning("Broadcast config is unavailable, using defaults: " + e.getMessage());
            return emptyConfig();
        }
    }

    @Override
    public void onEvent(KernelConfigUpdateEvent event) {
        loadBroadcasts();
    }

    @Override
    public void updateConfig(Config config) {
        if (config == null) {
            return;
        }
        this.broadcastConfig = config;
        loadBroadcasts();
    }

    @Override
    public Optional<BroadcastModel> getGlobalBroadcast() {
        return Optional.ofNullable(globalBroadcast);
    }

    @Override
    public List<BroadcastModel> getLocaleBroadcasts() {
        return List.copyOf(localeBroadcasts);
    }

    @Override
    public Optional<BroadcastModel> getLocaleBroadcast(String name) {
        return localeBroadcasts.stream()
                .filter(bct -> bct.getName().equals(name))
                .findFirst();
    }

    @Override
    public List<BroadcastModel> getBroadcastsForServer(String serverName) {
        return serverBroadcasts.getOrDefault(serverName, List.of());
    }

    @Override
    public List<String> getMessages(String serverName) {
        return serverBroadcasts.getOrDefault(serverName, List.of()).stream()
                .flatMap(bct -> bct.getMessages().stream())
                .distinct()
                .toList();
    }

    @Override
    public String getPrefix(String serverName) {
        List<BroadcastModel> broadcasts = serverBroadcasts.getOrDefault(serverName, List.of());
        if (broadcasts.isEmpty()) {
            return "";
        }
// Locale broadcasts follow global, so the last non-empty prefix wins (locale overrides global).
        for (int i = broadcasts.size() - 1; i >= 0; i--) {
            String prefix = broadcasts.get(i).getPrefix();
            if (prefix != null && !prefix.isEmpty()) {
                return prefix;
            }
        }
        String globalPrefix = broadcastConfig == null
                ? null
                : broadcastConfig.get(BroadcastConfigKey.GLOBAL_PREFIX);
        return globalPrefix == null ? "" : globalPrefix;
    }

    @Override
    public int getMessageCount(String serverName) {
        return getMessages(serverName).size();
    }

    @Override
    public AnnouncementResult announce(AnnouncementRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("announcement request is required");
        }
        List<UServer> servers = resolveAnnouncementServers(request.scope(), request.target());
        String text = announcementPrefix() + request.message();
        deliver(request.scope(), servers,
                announcementRenderRequest(text, null),
                server -> announcementRenderRequest(text, server.getName()));
        return new AnnouncementResult(request.scope(), request.target(), servers.size());
    }

    private String announcementPrefix() {
        Config config = broadcastConfig;
        if (config == null) {
            return "";
        }
        String prefix = config.get(BroadcastConfigKey.ANNOUNCEMENT_PREFIX);
        return prefix == null ? "" : prefix;
    }

    private List<UServer> resolveAnnouncementServers(AnnouncementScope scope, String target) {
        return switch (scope) {
            case ALL -> serverService.getAllServers();
            case SERVER -> serverService.getServer(target)
                    .map(List::of)
                    .orElseThrow(() -> new IllegalArgumentException("unknown server: " + target));
            case CHANNEL -> channelService.getChannel(target)
                    .map(Channel::getServers)
                    .orElseThrow(() -> new IllegalArgumentException("unknown channel: " + target));
        };
    }

    private static TextRenderRequest announcementRenderRequest(String text, String serverName) {
        PlaceholderContext context = PlaceholderContext.builder()
                .serverName(serverName)
                .build();
        return TextRenderRequest.of(text, null, context, null);
    }

    /**
     * Shared delivery core: {@code all} broadcasts once proxy-wide, while scoped delivery sends
     * to each resolved backend server with its own render request.
     */
    private int deliver(AnnouncementScope scope, List<UServer> servers,
                        TextRenderRequest allRequest, Function<UServer, TextRenderRequest> serverRequest) {
        if (scope == AnnouncementScope.ALL) {
            actionService.broadcastToAll(allRequest);
            return servers.size();
        }
        for (UServer server : servers) {
            actionService.broadcastToServer(server, serverRequest.apply(server));
        }
        return servers.size();
    }

    @Override
    public void broadcastPlayerJoin(UPlayer player, UServer currentServer, UServer previousServer) {
        String currentChannelName = channelService.getChannelForServer(currentServer.getName())
                .map(Channel::getName).orElse(null);
        String previousChannelName = previousServer != null
                ? channelService.getChannelForServer(previousServer.getName()).map(Channel::getName).orElse(null)
                : null;
        boolean isChannelSwitch = previousServer != null
                && !Objects.equals(currentChannelName, previousChannelName);

        boolean overlay = getConfig().getBoolean(BroadcastConfigKey.ENTRY_HIERARCHICAL_OVERLAY);
        // Level 1 (highest): Player switches channel
        if (isChannelSwitch) {
            if (!getConfig().getBoolean(BroadcastConfigKey.CHANNEL_ENABLED)) return;
            String message = getConfig().get(BroadcastConfigKey.CHANNEL_JOIN_MESSAGE);
            PlaceholderContext context = contextOf(player, currentServer.getName());
            logToConsole(placeholderService.resolve(message, context));
            // A JOIN goes to the channel being entered (the current one).
            broadcastByScope(TextRenderRequest.of(message, player, context, null),
                    getConfig().get(BroadcastConfigKey.CHANNEL_SCOPE), currentServer.getName());
            if (overlay) return;
        }
        // Level 2 (lowest): Player joins backend
        if (!getConfig().getBoolean(BroadcastConfigKey.BACKEND_ENABLED)) return;
        String message = getConfig().get(BroadcastConfigKey.BACKEND_JOIN_MESSAGE);
        PlaceholderContext context = contextOf(player, currentServer.getName());
        logToConsole(placeholderService.resolve(message, context));
        broadcastByScope(TextRenderRequest.of(message, player, context, null),
                getConfig().get(BroadcastConfigKey.BACKEND_SCOPE), currentServer.getName());
    }

    @Override
    public void broadcastProxyJoin(UPlayer player) {
        broadcastProxy(BroadcastConfigKey.PROXY_JOIN_MESSAGE, player);
    }

    @Override
    public void broadcastProxyLeave(UPlayer player) {
        broadcastProxy(BroadcastConfigKey.PROXY_LEAVE_MESSAGE, player);
    }

    /**
     * Shared proxy-scope entry/exit broadcast: resolve the template and send proxy-wide.
     */
    private void broadcastProxy(BroadcastConfigKey messageKey, UPlayer player) {
        if (!getConfig().getBoolean(BroadcastConfigKey.PROXY_ENABLED)) return;
        String message = getConfig().get(messageKey);
        PlaceholderContext context = contextOf(player,
                player.getCurrentServer().map(UServer::getName).orElse(null));
        logToConsole(placeholderService.resolve(message, context));
        actionService.broadcastToAll(TextRenderRequest.of(message, player, context, null));
    }

    @Override
    public void broadcastPlayerLeave(UPlayer player, UServer previousServer) {
        String currentServerName = player.getCurrentServer().map(UServer::getName).orElse(null);
        String previousChannelName = channelService.getChannelForServer(previousServer.getName())
                .map(Channel::getName).orElse(null);
        String currentChannelName = currentServerName != null
                ? channelService.getChannelForServer(currentServerName).map(Channel::getName).orElse(null)
                : null;
        boolean isChannelSwitch = currentServerName != null
                && !Objects.equals(previousChannelName, currentChannelName);

        boolean overlay = getConfig().getBoolean(BroadcastConfigKey.ENTRY_HIERARCHICAL_OVERLAY);
        // Level 1 (highest): Player switches channel
        if (isChannelSwitch) {
            if (!getConfig().getBoolean(BroadcastConfigKey.CHANNEL_ENABLED)) return;
            String message = getConfig().get(BroadcastConfigKey.CHANNEL_LEAVE_MESSAGE);
            PlaceholderContext context = contextOf(player, previousServer.getName());
            logToConsole(placeholderService.resolve(message, context));
            // A LEAVE goes to the channel being left (the previous one).
            broadcastByScope(TextRenderRequest.of(message, player, context, null),
                    getConfig().get(BroadcastConfigKey.CHANNEL_SCOPE), previousServer.getName());
            if (overlay) return;
        }
        // Level 2 (lowest): Player leaves backend
        if (!getConfig().getBoolean(BroadcastConfigKey.BACKEND_ENABLED)) return;
        String message = getConfig().get(BroadcastConfigKey.BACKEND_LEAVE_MESSAGE);
        PlaceholderContext context = contextOf(player, previousServer.getName());
        logToConsole(placeholderService.resolve(message, context));
        broadcastByScope(TextRenderRequest.of(message, player, context, null),
                getConfig().get(BroadcastConfigKey.BACKEND_SCOPE), previousServer.getName());
    }

    /**
     * Deliver a join/leave message according to the configured scope.
     *
     * @param targetServerName server to target: the channel/server being joined for a JOIN,
     *                         the one being left for a LEAVE (never resolved from the player,
     *                         whose current server already changed by the time a LEAVE is
     *                         emitted); for {@code scope} {@code "channel"} it selects the
     *                         channel containing that server
     */
    private void broadcastByScope(TextRenderRequest request, String scope, String targetServerName) {
        String normalized = scope == null ? "" : scope.toLowerCase(Locale.ROOT);
        switch (normalized) {
            case "proxy", "all" -> deliver(AnnouncementScope.ALL, List.of(),
                    request, server -> request);
            case "channel" -> channelService.getChannelForServer(targetServerName)
                    .ifPresent(channel -> deliver(AnnouncementScope.CHANNEL,
                            channel.getServers(), request, server -> request));
            default -> serverService.getServer(targetServerName)
                    .ifPresent(server -> deliver(AnnouncementScope.SERVER,
                            List.of(server), request, target -> request));
        }
    }

    private static PlaceholderContext contextOf(UPlayer player, String serverName) {
        return PlaceholderContext.builder()
                .player(player)
                .serverName(serverName)
                .build();
    }

    private void logToConsole(String message) {
        if (getConfig().get(BroadcastConfigKey.ENTRY_LOG_TO_CONSOLE)) {
            loggerService.info("[Broadcast] " + message);
        }
    }

    private void loadBroadcasts() {
        globalBroadcast = null;
        localeBroadcasts.clear();
        serverBroadcasts.clear();

        boolean globalEnabled = broadcastConfig.get(BroadcastConfigKey.GLOBAL_ENABLED);
        boolean localeEnabled = broadcastConfig.get(BroadcastConfigKey.LOCALE_ENABLED);

        if (globalEnabled) {
            String globalPrefix = broadcastConfig.get(BroadcastConfigKey.GLOBAL_PREFIX);
            List<String> globalMessages = broadcastConfig.get(BroadcastConfigKey.GLOBAL_MESSAGE_LIST.getKey(), List.of());

            globalBroadcast = new BroadcastModel(
                    "global",
                    globalPrefix,
                    globalMessages,
                    channelService.getAllChannels(),
                    serverService.getAllServers()
            );
        }

        if (localeEnabled) {
            Map<String, Object> broadcastMap = broadcastConfig.get(BroadcastConfigKey.LOCALE_BROADCAST_LIST.getKey(), Map.of());
            broadcastMap.forEach((key, value) -> {
                String pathPrefix = BroadcastConfigKey.LOCALE_BROADCAST_LIST.getKey() + "." + key;
                boolean enabled = broadcastConfig.get(pathPrefix + ".enable", localeDefaults.bool("enable", false));
                if (enabled) {
                    String prefix = broadcastConfig.get(pathPrefix + ".prefix", localeDefaults.string("prefix", ""));
                    List<String> messageList = broadcastConfig.get(pathPrefix + ".message-list",
                            localeDefaults.list("message-list", List.of()));
                    List<String> serverNames = broadcastConfig.get(pathPrefix + ".server-list",
                            localeDefaults.list("server-list", List.of()));
                    List<String> channelNames = broadcastConfig.get(pathPrefix + ".channel-list",
                            localeDefaults.list("channel-list", List.of()));

                    List<UServer> servers = serverNames.stream()
                            .filter(name -> name != null && !name.isBlank())
                            .map(serverService::getServer)
                            .filter(Optional::isPresent)
                            .map(Optional::get)
                            .toList();

                    List<Channel> channels = channelNames.stream()
                            .filter(name -> name != null && !name.isBlank())
                            .map(channelService::getChannel)
                            .filter(Optional::isPresent)
                            .map(Optional::get)
                            .toList();

                    BroadcastModel localeBct = new BroadcastModel(key, prefix, messageList, channels, servers);
                    localeBroadcasts.add(localeBct);
                }
            });
        }
        buildServerBroadcastsMap();
    }

    private void buildServerBroadcastsMap() {
        serverService.getAllServers().forEach(server -> {
            List<BroadcastModel> broadcasts = new ArrayList<>();
            if (globalBroadcast != null) {
                broadcasts.add(globalBroadcast);
            }
            serverBroadcasts.put(server.getName(), broadcasts);
        });
        localeBroadcasts.forEach(bct ->
                bct.getServers().forEach(server ->
                        serverBroadcasts.computeIfAbsent(server.getName(), k -> new ArrayList<>())
                                .add(bct)
                )
        );
    }

    private void startScheduler() {
        if (broadcastTaskHandle != null) return;

        long interval = getConfig().get(BroadcastConfigKey.INTERVAL);
        boolean globalEnabled = getConfig().getBoolean(BroadcastConfigKey.GLOBAL_ENABLED);
        boolean localeEnabled = getConfig().getBoolean(BroadcastConfigKey.LOCALE_ENABLED);

        if (!globalEnabled && !localeEnabled) return;

        // scheduleAtFixedRate rejects non-positive periods; skip instead of crashing the reload.
        if (interval <= 0) {
            loggerService.warning("Broadcast interval must be positive, timed broadcast disabled. (got " + interval + ")");
            return;
        }

        broadcastTaskHandle = scheduler.scheduleAtFixedRate(
                () -> {
                    // Broadcast once per server (not per online player) to avoid duplicate messages.
                    serverService.getAllServers().forEach(server -> {
                        String serverName = server.getName();
                        List<String> messages = getMessages(serverName);
                        if (messages.isEmpty()) return;

                        String prefix = getPrefix(serverName);
                        String message = messages.get((int) (Math.random() * messages.size()));
                        String text = prefix + message;
                        deliver(AnnouncementScope.SERVER, List.of(server),
                                announcementRenderRequest(text, serverName),
                                target -> announcementRenderRequest(text, target.getName()));
                    });
                },
                interval,
                interval,
                TimeUnit.SECONDS
        );
    }

    private void stopScheduler() {
        if (broadcastTaskHandle != null) {
            broadcastTaskHandle.cancel();
            broadcastTaskHandle = null;
        }
    }

    private void executeTimedBroadcast() {
// Log and keep the timer alive when a scheduled broadcast throws.

    }
}

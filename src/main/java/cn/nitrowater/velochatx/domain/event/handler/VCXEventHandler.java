package cn.nitrowater.velochatx.domain.event.handler;

import cn.nitrowater.velochatx.domain.broadcast.BroadcastConfigKey;
import cn.nitrowater.velochatx.domain.broadcast.BroadcastService;
import cn.nitrowater.velochatx.domain.channel.ChannelService;
import cn.nitrowater.velochatx.domain.chat.ChatConfigKey;
import cn.nitrowater.velochatx.domain.chat.ChatService;
import cn.nitrowater.velochatx.domain.event.VeloChatXGameEventHandler;
import cn.nitrowater.velochatx.domain.event.player.PlayerJoinServerEvent;
import cn.nitrowater.velochatx.domain.event.player.PlayerPostConnectEvent;
import cn.nitrowater.velochatx.domain.player.BanDuration;
import cn.nitrowater.velochatx.domain.player.BanStatus;
import cn.nitrowater.velochatx.domain.player.PlayerAttribution;
import cn.nitrowater.velochatx.domain.player.PlayerService;
import cn.nitrowater.velochatx.domain.server.ServerService;
import cn.nitrowater.velochatx.domain.shared.VeloChatXCustomMessage;
import cn.nitrowater.velochatx.domain.shared.VeloChatXSystemMessage;
import cn.nitrowater.velochatx.domain.tablist.TabListService;
import cn.nitrowater.velochatx.domain.tablist.TabListUpdateTask;
import cn.nitrowater.waterapi.domain.event.player.PlayerChatEvent;
import cn.nitrowater.waterapi.domain.event.player.PlayerDisconnectEvent;
import cn.nitrowater.waterapi.domain.event.player.PlayerLoginEvent;
import cn.nitrowater.waterapi.domain.logger.MessageLoggerService;
import cn.nitrowater.waterapi.domain.message.MessageService;
import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.model.UServer;
import cn.nitrowater.waterapi.domain.model.WProxyServer;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholderContext;
import cn.nitrowater.waterapi.domain.shared.common.ChatFormatModel;
import cn.nitrowater.waterapi.domain.shared.common.WColor;
import cn.nitrowater.waterapi.domain.shared.service.SchedulerService;
import cn.nitrowater.waterapi.domain.spi.PlayerActionService;
import cn.nitrowater.waterapi.utils.MessageConverter;

import java.io.IOException;
import java.util.IllegalFormatException;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Chat event handler implementation.
 * Handles player chat events with ban word filtering and message formatting.
 */
public class VCXEventHandler implements VeloChatXGameEventHandler {

    private final ChatService chatService;
    private final PlayerActionService playerActionService;
    private final MessageService messageService;
    private final ChannelService channelService;
    private final PlayerService playerService;
    private final MessageLoggerService messageLoggerService;
    private final WProxyServer wProxyServer;
    private final ServerService serverService;
    private final BroadcastService broadcastService;
    private final TabListService tabListService;
    private final SchedulerService scheduler;

    public VCXEventHandler(ChatService chatService, PlayerActionService playerActionService, MessageService messageService, ChannelService channelService, PlayerService playerService, MessageLoggerService messageLoggerService, WProxyServer wProxyServer, ServerService serverService, BroadcastService broadcastService, TabListService tabListService, SchedulerService scheduler) {
        this.chatService = chatService;
        this.playerActionService = playerActionService;
        this.messageService = messageService;
        this.channelService = channelService;
        this.playerService = playerService;
        this.messageLoggerService = messageLoggerService;
        this.wProxyServer = wProxyServer;
        this.serverService = serverService;
        this.broadcastService = broadcastService;
        this.tabListService = tabListService;
        this.scheduler = scheduler;
    }

    @Override
    public void onChat(PlayerChatEvent event) {
        UPlayer player = event.getPlayer();
        UUID uuid = player.getUuid();
        String message = event.getMessage();
        PlayerAttribution sourceAttrs = playerService.getOrCreateAttrs(uuid);
        // source player chat offline
        if (sourceAttrs.isChatOffLine()) {
            return;
        }
        // Cross-server chat ban: banned players can still receive messages but cannot send them.
        // The ban notice is sent once when banned (and once on login if offline); chat attempts
        // are blocked silently so a banned player is not spammed on every message.
        if (playerService.getBanStatus(uuid).isPresent()) {
            return;
        }
        String finalMessage = chatService.formatMessage(message, player);
        if (chatService.getBooleanConfig(ChatConfigKey.BAN_WORDS_ENABLED)) {
            if (chatService.hasBannedWords(message)) {
// Resolve locale live: the cached UPlayer is created before the client sends settings.
                String banWordsMessage = player.getEffectiveLocale()
                        .map(locale -> messageService.getMessage(
                                VeloChatXCustomMessage.BAN_WORDS.getKey(), locale.getLanguage()))
                        .orElseGet(() -> messageService.getMessage(VeloChatXCustomMessage.BAN_WORDS.getKey()));
                playerActionService.sendMessage(
                        player,
                        banWordsMessage,
                        WColor.RED
                );
                if (chatService.getBooleanConfig(ChatConfigKey.BAN_WORDS_LOG)) {
// Include the player in the context because the log template starts with {Player}.
                    PlaceholderContext ctx = PlaceholderContext.builder()
                            .player(player)
                            .serverName(player.getCurrentServer().map(UServer::getName).orElse(null))
                            .dynamicParams(Map.of("message", finalMessage))
                            .build();
// Ban-word logs are system messages (system-message/*.yml), not kernel plugin messages.
                    messageLoggerService.auto(
                            messageService.getSystemMessage(VeloChatXSystemMessage.BAN_WORDS_LOG.getKey()),
                            ctx
                    );
                }
                return;
            }
        }
        if (chatService.getBooleanConfig(ChatConfigKey.LOG_CHAT_ENABLED)) {
            messageLoggerService.getLoggerService().info(finalMessage);
        }
        if (chatService.getBooleanConfig(ChatConfigKey.CROSSING_CHAT_ENABLED)) {
            String sourceServerName = player.getCurrentServer()
                    .map(UServer::getName)
                    .orElse("unknown");

            wProxyServer.getAllOnlinePlayers().forEach(innerPlayer -> {
                UUID innerUuid = innerPlayer.getUuid();
                PlayerAttribution attrs = playerService.getOrCreateAttrs(innerUuid);
                String playerServerName = innerPlayer.getCurrentServer()
                        .map(UServer::getName)
                        .orElse("unknown");
                if (attrs.isChatOffLine()) return;
                // blocked list - silent block
                if (attrs.isBlocked(uuid)) return;
                // filter same server
                if (playerServerName.equals(sourceServerName)) return;
                // same channel communicate
                if (channelService.canCommunicate(playerServerName, sourceServerName)) {
                    sendFormatted(innerPlayer, finalMessage);
                }
            });
        }
    }

    /**
     * Send a chat message using the configured chat format model
     * (none / legacy / mini-message).
     */
    private void sendFormatted(UPlayer target, String message) {
        ChatFormatModel model = chatService.getChatFormatModel();
        if (model == ChatFormatModel.NONE) {
            playerActionService.sendMessage(target, message);
        } else {
            playerActionService.sendComponent(target, MessageConverter.convert(model, message));
        }
    }

    @Override
    public void onJoinServer(PlayerJoinServerEvent event) {
        UPlayer player = event.getPlayer();
        // Load locale
        player.getEffectiveLocale().ifPresent(lang -> {
            try {
                messageLoggerService.getPluginMessageService().loadLocale(lang.getLanguage());
            } catch (IOException e) {
                messageLoggerService.warn(VeloChatXCustomMessage.MESSAGE_LOCALE_CANT_LOAD, player.getLoginName(), lang);
            }
        });
        // Broadcast join/leave messages
        UServer currServer = serverService.getOrCreate(event.getServerName());
        UServer prevServer = Optional.ofNullable(event.getPreviousServerName())
                .map(serverService::getOrCreate)
                .orElse(null);
        // Leave the previous server/channel first (hierarchical), then join the new one.
        if (prevServer != null) {
            broadcastService.broadcastPlayerLeave(player, prevServer);
        }
        broadcastService.broadcastPlayerJoin(player, currServer, prevServer);
        // Send channel welcome message (servers without a channel are skipped)
        channelService.getChannelForServer(currServer.getName()).ifPresent(channel -> {
            if (!channel.isWelcomeEnabled()) {
                return;
            }
            String welcomeMessage = messageLoggerService
                    .getPlaceholderService()
                    .resolve(
                            channel.getWelcomeMessage(),
                            PlaceholderContext.builder()
                                    .player(player)
                                    .serverName(currServer.getName())
                                    .build()
                    );
            playerActionService.sendMessage(player, welcomeMessage);
        });
    }

    @Override
    public void onPostConnect(PlayerPostConnectEvent event) {
        UPlayer player = event.getPlayer();
        UUID joinerUuid = player.getUuid();
        queueTabListSync(joinerUuid);
        // Re-apply after the backend's initial PlayerInfoUpdate may reset display names.
        scheduler.schedule(() -> {
            if (wProxyServer.getPlayer(joinerUuid).isPresent()) {
                repairTabListAfterBackendUpdate(joinerUuid);
            }
        }, 1, TimeUnit.SECONDS);
    }

    private void repairTabListAfterBackendUpdate(UUID joinerUuid) {
        long now = System.currentTimeMillis();
        wProxyServer.getAllOnlinePlayers().forEach(viewer -> {
            UUID viewerUuid = viewer.getUuid();
            tabListService.queueUpdate(new TabListUpdateTask(
                    viewerUuid,
                    joinerUuid,
                    TabListUpdateTask.UpdateType.ADD,
                    now
            ));
            tabListService.queueUpdate(new TabListUpdateTask(
                    joinerUuid,
                    viewerUuid,
                    TabListUpdateTask.UpdateType.ADD,
                    now
            ));
        });
    }

    private void queueTabListSync(UUID joinerUuid) {
        long now = System.currentTimeMillis();
        wProxyServer.getAllOnlinePlayers().forEach(viewer -> {
            UUID viewerUuid = viewer.getUuid();
            // Ensure the joining player's tab list owns an entry for this proxy player.
            tabListService.queueUpdate(new TabListUpdateTask(
                    viewerUuid,
                    joinerUuid,
                    TabListUpdateTask.UpdateType.ADD,
                    now
            ));
            // Ensure this viewer's tab list still owns the joining player's entry.
            tabListService.queueUpdate(new TabListUpdateTask(
                    joinerUuid,
                    viewerUuid,
                    TabListUpdateTask.UpdateType.ADD,
                    now
            ));
            // Re-apply the formatted display name in every viewer's tab list.
            tabListService.queueUpdate(new TabListUpdateTask(
                    viewerUuid,
                    TabListUpdateTask.UpdateType.ENTRY,
                    now
            ));
            // The online counts in the header/footer changed for everyone.
            tabListService.queueUpdate(new TabListUpdateTask(
                    viewerUuid,
                    TabListUpdateTask.UpdateType.HEADER_FOOTER,
                    now
            ));
        });
    }

    /**
     * Show the sender why their cross-server chat message was not forwarded.
     */
    private void sendBanNotice(UPlayer player, BanStatus status) {
        if (status.permanent()) {
            playerActionService.sendMessage(player,
                    localizedMessage(VeloChatXCustomMessage.BANNED_PERMANENT, player), WColor.RED);
            return;
        }
        String template = localizedMessage(VeloChatXCustomMessage.BANNED, player);
        String text;
        try {
            text = String.format(template, BanDuration.format(status.remaining()));
        } catch (IllegalFormatException e) {
            text = template;
        }
        playerActionService.sendMessage(player, text, WColor.RED);
    }

    private String localizedMessage(VeloChatXCustomMessage message, UPlayer player) {
        return player.getEffectiveLocale()
                .map(locale -> messageService.getMessage(message.getKey(), locale.getLanguage()))
                .orElseGet(() -> messageService.getMessage(message.getKey()));
    }

    @Override
    public void onLogin(PlayerLoginEvent event) {
        UPlayer player = event.getPlayer();
        // storeOrUpdatePlayerBaseInfo returns true when the player ALREADY existed.
        boolean isFirstJoin = !playerService.storeOrUpdatePlayerBaseInfo(player);
        // Banned players banned while offline get their one-time notice on login.
        playerService.getBanStatus(player.getUuid())
                .ifPresent(status -> sendBanNotice(player, status));
        // Broadcast proxy join (broadcast to all)
        broadcastService.broadcastProxyJoin(player);
        // Send welcome message
        if (broadcastService.getBooleanConfig(BroadcastConfigKey.WELCOME_ENABLED)) {
            if (isFirstJoin || !broadcastService.getBooleanConfig(BroadcastConfigKey.WELCOME_ONLY_FIRST_JOIN)) {
                String welcomeMessage = messageLoggerService
                        .getPlaceholderService()
                        .resolve(
                                broadcastService.getConfig(BroadcastConfigKey.WELCOME_MESSAGE),
                                PlaceholderContext.builder()
                                        .player(player)
                                        .build()
                        );
                playerActionService.sendMessage(player, welcomeMessage);
            }
        }
    }

    @Override
    public void onDisconnect(PlayerDisconnectEvent event) {
        UPlayer player = event.getPlayer();
        // Broadcast proxy leave (broadcast to all)
        broadcastService.broadcastProxyLeave(player);
        playerService.updateLeaveTime(player.getUuid(), System.currentTimeMillis());
        UUID uuid = player.getUuid();
        long now = System.currentTimeMillis();
        wProxyServer.getAllOnlinePlayers().forEach(onlinePlayer -> {
            tabListService.queueUpdate(new TabListUpdateTask(
                    uuid,
                    onlinePlayer.getUuid(),
                    TabListUpdateTask.UpdateType.REMOVE,
                    now
            ));
            tabListService.queueUpdate(new TabListUpdateTask(
                    onlinePlayer.getUuid(),
                    TabListUpdateTask.UpdateType.HEADER_FOOTER,
                    now
            ));
        });
        // Drop the in-memory attribution (reloaded from DB on next join)
        playerService.removePlayer(uuid);
    }
}

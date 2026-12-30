package cn.nitrowater.velochatx.commands;

import cn.nitrowater.velochatx.domain.broadcast.AnnouncementRequest;
import cn.nitrowater.velochatx.domain.broadcast.AnnouncementResult;
import cn.nitrowater.velochatx.domain.broadcast.AnnouncementScope;
import cn.nitrowater.velochatx.domain.broadcast.BroadcastService;
import cn.nitrowater.velochatx.domain.channel.Channel;
import cn.nitrowater.velochatx.domain.channel.ChannelService;
import cn.nitrowater.velochatx.domain.server.ServerService;
import cn.nitrowater.velochatx.domain.shared.CommandHelper;
import cn.nitrowater.velochatx.domain.shared.VeloChatXCustomMessage;
import cn.nitrowater.velochatx.domain.shared.VeloChatXSystemMessage;
import cn.nitrowater.waterapi.domain.model.UServer;
import cn.nitrowater.waterapi.domain.spi.CommandHandler;
import cn.nitrowater.waterapi.domain.spi.CommandSource;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Handles {@code /velochatx announce [all|server <id>|channel <name>] <message...>}.
 * <p>
 * The message tail is kept as one free-form string. Without an explicit scope the
 * announcement is sent to the whole proxy; {@code proxy} remains accepted as an alias for
 * {@code all}.
 * </p>
 */
public class AnnounceCommandHandler implements CommandHandler {

    private static final List<String> SCOPE_SUGGESTIONS = List.of("all", "server", "channel");

    private final BroadcastService broadcastService;
    private final ServerService serverService;
    private final ChannelService channelService;
    private final CommandHelper helper;

    public AnnounceCommandHandler(BroadcastService broadcastService,
                                  ServerService serverService,
                                  ChannelService channelService,
                                  CommandHelper helper) {
        this.broadcastService = broadcastService;
        this.serverService = serverService;
        this.channelService = channelService;
        this.helper = helper;
    }

    @Override
    public boolean execute(CommandSource source, String[] args) {
        if (args.length < 2) {
            return argumentsError(source);
        }
        String scopeToken = args[1].toLowerCase(Locale.ROOT);
        AnnouncementScope scope = AnnouncementScope.fromToken(scopeToken).orElse(null);
        String target = null;
        int messageStart;
        if (scope == null) {
            scope = AnnouncementScope.ALL;
            messageStart = 1;
        } else if (scope == AnnouncementScope.ALL) {
            messageStart = 2;
        } else {
            if (args.length < 4) {
                return argumentsError(source);
            }
            target = args[2];
            messageStart = 3;
        }
        if (messageStart >= args.length) {
            return argumentsError(source);
        }
        String message = String.join(" ", Arrays.copyOfRange(args, messageStart, args.length));
        if (message.isBlank()) {
            return argumentsError(source);
        }
        if (scope == AnnouncementScope.SERVER && serverService.getServer(target).isEmpty()) {
            helper.sendError(source, VeloChatXSystemMessage.ANNOUNCE_UNKNOWN_SERVER, target);
            return false;
        }
        if (scope == AnnouncementScope.CHANNEL && channelService.getChannel(target).isEmpty()) {
            helper.sendError(source, VeloChatXSystemMessage.ANNOUNCE_UNKNOWN_CHANNEL, target);
            return false;
        }
        try {
            AnnouncementResult result = broadcastService.announce(
                    new AnnouncementRequest(message, scope, target));
            helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.ANNOUNCE_SUCCESS, source,
                    result.scope().token(), result.serverCount()));
            return true;
        } catch (IllegalArgumentException e) {
            helper.sendError(source, VeloChatXSystemMessage.ANNOUNCE_FAILURE, e.getMessage());
            return false;
        }
    }

    private boolean argumentsError(CommandSource source) {
        helper.sendError(source, VeloChatXCustomMessage.INCORRECT_COMMAND_ARGUMENTS);
        helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.ANNOUNCE_COMMAND_FORMAT, source));
        return false;
    }

    @Override
    public List<String> tabComplete(CommandSource source, String[] args) {
        if (args.length == 2) {
            return SCOPE_SUGGESTIONS;
        }
        if (args.length == 3) {
            AnnouncementScope scope = AnnouncementScope.fromToken(args[1])
                    .orElse(AnnouncementScope.ALL);
            if (scope == AnnouncementScope.SERVER) {
                return serverService.getAllServers().stream()
                        .map(UServer::getName)
                        .sorted()
                        .toList();
            }
            if (scope == AnnouncementScope.CHANNEL) {
                return channelService.getAllChannels().stream()
                        .map(Channel::getName)
                        .sorted()
                        .toList();
            }
        }
        return List.of();
    }
}

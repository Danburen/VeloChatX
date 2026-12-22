package cn.nitrowater.velochatx.commands;

import cn.nitrowater.velochatx.domain.remote.RemoteClient;
import cn.nitrowater.velochatx.domain.remote.credential.RemoteCredentialService;
import cn.nitrowater.velochatx.domain.shared.CommandHelper;
import cn.nitrowater.velochatx.domain.shared.VeloChatXCustomMessage;
import cn.nitrowater.velochatx.domain.shared.VeloChatXSystemMessage;
import cn.nitrowater.waterapi.domain.spi.CommandHandler;
import cn.nitrowater.waterapi.domain.spi.CommandSource;

import java.util.List;
import java.util.Locale;

/**
 * Handles {@code /velochatx remote <set|status|connect|disconnect>}.
 * <p>
 * The api key is accepted as an argument but never echoed: status and logs only show
 * {@code nw_****<last4>}.
 * </p>
 */
public class RemoteCommandHandler implements CommandHandler {

    private static final List<String> ACTIONS = List.of("set", "status", "connect", "disconnect");

    private final RemoteClient client;
    private final RemoteCredentialService credentials;
    private final CommandHelper helper;

    public RemoteCommandHandler(RemoteClient client,
                                RemoteCredentialService credentials,
                                CommandHelper helper) {
        this.client = client;
        this.credentials = credentials;
        this.helper = helper;
    }

    @Override
    public boolean execute(CommandSource source, String[] args) {
        if (args.length < 2) {
            helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.REMOTE_COMMAND_FORMAT, source));
            return true;
        }
        return switch (args[1].toLowerCase(Locale.ROOT)) {
            case "set" -> set(source, args);
            case "status" -> status(source, args);
            case "connect" -> connect(source, args);
            case "disconnect" -> disconnect(source, args);
            default -> {
                helper.sendError(source, VeloChatXCustomMessage.UNKNOWN_COMMAND);
                helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.REMOTE_COMMAND_FORMAT, source));
                yield false;
            }
        };
    }

    private boolean set(CommandSource source, String[] args) {
        if (args.length != 3) {
            return argumentsError(source);
        }
        try {
            credentials.setKey(args[2]);
        } catch (IllegalArgumentException e) {
            helper.sendError(source, VeloChatXSystemMessage.REMOTE_SET_FAILURE);
            return false;
        }
        helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.REMOTE_SET_SUCCESS,
                source, credentials.instanceId().orElse("<none>")));
        client.start();
        return true;
    }

    private boolean status(CommandSource source, String[] args) {
        if (args.length != 2) {
            return argumentsError(source);
        }
        RemoteClient.RemoteStatusInfo info = client.statusInfo();
        helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.REMOTE_STATUS_TITLE, source));
        helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.REMOTE_STATUS_LINE,
                source, info.configured(), info.connectionState(), info.key(),
                info.instanceId(), info.displayName()));
        helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.REMOTE_STATUS_DETAIL_LINE,
                source, info.queuedResults(),
                info.lastEventId().isEmpty() ? "-" : info.lastEventId(),
                info.haltReason().isEmpty() ? "-" : info.haltReason()));
        return true;
    }

    private boolean connect(CommandSource source, String[] args) {
        if (args.length != 2) {
            return argumentsError(source);
        }
        if (!credentials.enabled() || !credentials.hasKey()) {
            helper.sendError(source, VeloChatXSystemMessage.REMOTE_DISABLED);
            return false;
        }
        client.start();
        helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.REMOTE_CONNECTED, source));
        return true;
    }

    private boolean disconnect(CommandSource source, String[] args) {
        if (args.length != 2) {
            return argumentsError(source);
        }
        client.pause();
        helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.REMOTE_DISCONNECTED, source));
        return true;
    }

    private boolean argumentsError(CommandSource source) {
        helper.sendError(source, VeloChatXCustomMessage.INCORRECT_COMMAND_ARGUMENTS);
        helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.REMOTE_COMMAND_FORMAT, source));
        return false;
    }

    @Override
    public List<String> tabComplete(CommandSource source, String[] args) {
        return args.length == 2 ? ACTIONS : List.of();
    }
}

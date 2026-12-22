package cn.nitrowater.velochatx.commands;

import cn.nitrowater.velochatx.domain.player.BanStatus;
import cn.nitrowater.velochatx.domain.player.BanDuration;
import cn.nitrowater.velochatx.domain.player.PlayerService;
import cn.nitrowater.velochatx.domain.shared.CommandHelper;
import cn.nitrowater.velochatx.domain.shared.ServiceFactory;
import cn.nitrowater.velochatx.domain.shared.VeloChatXCustomMessage;
import cn.nitrowater.velochatx.domain.shared.VeloChatXSystemMessage;
import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.model.WProxyServer;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholderContext;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholderService;
import cn.nitrowater.waterapi.domain.spi.CommandHandler;
import cn.nitrowater.waterapi.domain.spi.CommandSource;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Handles player-facing {@code /velochatx} subcommands: {@code on}, {@code off}, {@code list},
 * {@code block}, {@code unblock} and {@code me}.
 */
public class PlayerCommandHandler implements CommandHandler {

    private final PlayerService playerService;
    private final WProxyServer proxyServer;
    private final PlaceholderService placeholderService;
    private final CommandHelper helper;

    public PlayerCommandHandler(ServiceFactory serviceFactory) {
        this(serviceFactory.getPlayerService(),
                serviceFactory.getWProxyServer(),
                serviceFactory.getKernel().getPlaceholderService(),
                serviceFactory.getCommandHelper());
    }

    PlayerCommandHandler(PlayerService playerService,
                         WProxyServer proxyServer,
                         PlaceholderService placeholderService,
                         CommandHelper helper) {
        this.playerService = playerService;
        this.proxyServer = proxyServer;
        this.placeholderService = placeholderService;
        this.helper = helper;
    }

    @Override
    public boolean execute(CommandSource source, String[] args) {
        Optional<UPlayer> optPlayer = helper.toUPlayer(source);
        if (optPlayer.isEmpty()) {
            return false;
        }
        UPlayer player = optPlayer.get();
        String subCommand = args[0].toLowerCase(Locale.ROOT);

        return switch (subCommand) {
            case "on" -> on(source, player, args, playerService);
            case "off" -> off(source, player, args, playerService);
            case "list" -> list(source, player, args, playerService);
            case "block", "unblock" -> blockOrUnblock(source, player, args, subCommand, playerService);
            case "me" -> me(source, player, args, playerService);
            default -> {
                helper.sendError(source, VeloChatXCustomMessage.UNKNOWN_COMMAND);
                yield false;
            }
        };
    }

    private boolean on(CommandSource source, UPlayer player, String[] args, PlayerService playerService) {
        if (args.length != 1) {
            return argumentsError(source, VeloChatXSystemMessage.ON_COMMAND_FORMAT);
        }
        playerService.setChatOffline(player.getUuid(), false);
        helper.sendSuccess(source, VeloChatXCustomMessage.ENABLE_VC_CHAT);
        return true;
    }

    private boolean off(CommandSource source, UPlayer player, String[] args, PlayerService playerService) {
        if (args.length != 1) {
            return argumentsError(source, VeloChatXSystemMessage.OFF_COMMAND_FORMAT);
        }
        playerService.setChatOffline(player.getUuid(), true);
        helper.sendInfo(source, "§4" + helper.getMessage(VeloChatXCustomMessage.DISABLE_VC_CHAT, source));
        return true;
    }

    private boolean list(CommandSource source, UPlayer player, String[] args, PlayerService playerService) {
        // /velochatx list [block]; bare `list` defaults to `block`
        if (args.length > 2 || (args.length == 2 && !args[1].equalsIgnoreCase("block"))) {
            helper.sendError(source, VeloChatXCustomMessage.INCORRECT_COMMAND_ARGUMENTS);
            helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.LIST_COMMAND_FORMAT, source));
            return false;
        }
        var attrs = playerService.getOrCreateAttrs(player.getUuid());
        if (attrs.getBlockedPlayers().isEmpty()) {
            helper.sendInfo(source, helper.getMessage(VeloChatXCustomMessage.EMPTY_LIST_SHOW, source));
            return true;
        }
        helper.sendSuccess(source, VeloChatXCustomMessage.REJECT_LIST_SHOW);
        attrs.getBlockedPlayers().forEach(uuid ->
                helper.sendInfo(source, "§6*§r " + resolvePlayerName(uuid)));
        return true;
    }

    private String resolvePlayerName(UUID uuid) {
        return proxyServer.getPlayer(uuid)
                .map(UPlayer::getLoginName)
                .orElseGet(() -> playerService.getPlayerName(uuid).orElse("Unknown"));
    }

    private boolean blockOrUnblock(CommandSource source, UPlayer player, String[] args,
                                   String subCommand, PlayerService playerService) {
        if (!helper.checkArgs(source, args, 2, 2)
                || !helper.checkNotSelf(source, args[1])) {
            return false;
        }
        Optional<UPlayer> optTarget = helper.getPlayer(args[1]);
        if (optTarget.isEmpty()) {
            helper.sendError(source, VeloChatXCustomMessage.FAIL_FIND_PLAYER);
            return false;
        }
        UPlayer target = optTarget.get();
        PlaceholderContext targetContext = helper.contextOf(target);
        if (subCommand.equals("block")) {
            playerService.blockPlayer(player.getUuid(), target.getUuid());
            helper.sendInfo(source, placeholderService.resolve(
                    helper.getMessage(VeloChatXCustomMessage.HAS_BLOCK, source), targetContext));
        } else {
            playerService.unblockPlayer(player.getUuid(), target.getUuid());
            helper.sendInfo(source, placeholderService.resolve(
                    helper.getMessage(VeloChatXCustomMessage.HAS_UNBLOCK, source), targetContext));
        }
        return true;
    }

    private boolean me(CommandSource source, UPlayer player, String[] args, PlayerService playerService) {
        if (args.length != 1) {
            return argumentsError(source, VeloChatXSystemMessage.ME_COMMAND_FORMAT);
        }
        var attrs = playerService.getOrCreateAttrs(player.getUuid());

        String chatValue = helper.getMessage(
                attrs.isChatOffLine()
                        ? VeloChatXSystemMessage.ME_CHAT_DISABLED_VALUE
                        : VeloChatXSystemMessage.ME_CHAT_ENABLED_VALUE,
                source);
        helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.ME_CHAT_LINE, source, chatValue));

        Optional<BanStatus> ban = playerService.getBanStatus(player.getUuid());
        String banValue;
        if (ban.isEmpty()) {
            banValue = helper.getMessage(VeloChatXSystemMessage.ME_BAN_NONE_VALUE, source);
        } else if (ban.get().permanent()) {
            banValue = helper.getMessage(VeloChatXSystemMessage.ME_BAN_PERMANENT_VALUE, source);
        } else {
            banValue = helper.getMessage(VeloChatXSystemMessage.ME_BAN_TEMPORARY_VALUE,
                    source, BanDuration.format(ban.get().remaining()));
        }
        helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.ME_BAN_LINE, source, banValue));

        Set<UUID> blockedPlayers = attrs.getBlockedPlayers();
        String blockedValue;
        if (blockedPlayers.isEmpty()) {
            blockedValue = helper.getMessage(VeloChatXSystemMessage.ME_BLOCKED_NONE_VALUE, source);
        } else {
            String names = blockedPlayers.stream()
                    .map(this::resolvePlayerName)
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .collect(Collectors.joining(", "));
            blockedValue = helper.getMessage(VeloChatXSystemMessage.ME_BLOCKED_LIST_VALUE, source, names);
        }
        helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.ME_BLOCKED_LINE, source, blockedValue));
        return true;
    }

    private boolean argumentsError(CommandSource source, VeloChatXSystemMessage usage) {
        helper.sendError(source, VeloChatXCustomMessage.INCORRECT_COMMAND_ARGUMENTS);
        helper.sendInfo(source, helper.getMessage(usage, source));
        return false;
    }

    @Override
    public List<String> tabComplete(CommandSource source, String[] args) {
        if (args.length != 2) {
            return List.of();
        }
        String subCommand = args[0].toLowerCase(Locale.ROOT);
        if ((subCommand.equals("block") || subCommand.equals("unblock")) && source.isPlayer()) {
            return helper.getPlayerNamesExcluding(source);
        }
        if (subCommand.equals("list")) {
            return List.of("block");
        }
        return List.of();
    }
}

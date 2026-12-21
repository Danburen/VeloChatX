package cn.nitrowater.velochatx.commands;

import cn.nitrowater.velochatx.domain.player.BanDuration;
import cn.nitrowater.velochatx.domain.player.BanEntry;
import cn.nitrowater.velochatx.domain.player.PlayerService;
import cn.nitrowater.velochatx.domain.shared.CommandHelper;
import cn.nitrowater.velochatx.domain.shared.VeloChatXCustomMessage;
import cn.nitrowater.velochatx.domain.shared.VeloChatXSystemMessage;
import cn.nitrowater.waterapi.domain.spi.CommandSource;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Handles {@code /velochatx ban <player> [duration]}, {@code /velochatx ban list} and
 * {@code /velochatx unban <player>}.
 * <p>Omitting the duration creates a permanent ban; a bare number uses seconds.</p>
 */
public class BanCommandHandler {

    private static final List<String> DURATION_SUGGESTIONS =
            List.of("1m", "1h", "1d", "7d", "1mo", "1y");

    /** Displayed in the ban list's Remaining time column for permanent bans. */
    private static final String PERMANENT_MARK = "-";

    private final PlayerService playerService;
    private final CommandHelper helper;

    public BanCommandHandler(PlayerService playerService, CommandHelper helper) {
        this.playerService = playerService;
        this.helper = helper;
    }

    /**
     * Dispatch one ban-related subcommand.
     *
     * @param source command source (console or administrator)
     * @param args   full command arguments, subcommand at index 0
     * @return false when arguments are invalid or the operation failed
     */
    public boolean execute(CommandSource source, String[] args) {
        String subCommand = args[0].toLowerCase(Locale.ROOT);
        return switch (subCommand) {
            case "ban" -> ban(source, args);
            case "unban" -> unban(source, args);
            default -> {
                helper.sendError(source, VeloChatXCustomMessage.UNKNOWN_COMMAND);
                yield false;
            }
        };
    }

    private boolean ban(CommandSource source, String[] args) {
        if (args.length >= 2 && "list".equalsIgnoreCase(args[1])) {
            return listBans(source, args);
        }
        if (!helper.checkArgs(source, args, 2, 3)) {
            helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.BAN_COMMAND_FORMAT, source));
            return false;
        }
        String targetName = args[1];
        if (source.isPlayer() && !helper.checkNotSelf(source, targetName)) {
            return false;
        }
        Duration duration = null;
        if (args.length == 3) {
            try {
                duration = BanDuration.parse(args[2]);
            } catch (IllegalArgumentException e) {
                helper.sendError(source, VeloChatXSystemMessage.BAN_INVALID_DURATION, args[2]);
                return false;
            }
        }
        Optional<UUID> targetUuid = playerService.findPlayerUuidByName(targetName);
        if (targetUuid.isEmpty()) {
            helper.sendError(source, VeloChatXCustomMessage.FAIL_FIND_PLAYER, targetName);
            return false;
        }
        String displayName = playerService.getPlayerName(targetUuid.get()).orElse(targetName);
        if (duration == null) {
            playerService.banPlayerPermanently(targetUuid.get());
            helper.sendSuccess(source, VeloChatXSystemMessage.BAN_PERMANENT_SUCCESS, displayName);
        } else {
            playerService.banPlayer(targetUuid.get(), duration);
            helper.sendSuccess(source, VeloChatXSystemMessage.BAN_SUCCESS,
                    displayName, BanDuration.format(duration));
        }
        return true;
    }

    private boolean listBans(CommandSource source, String[] args) {
        if (args.length != 2) {
            helper.sendError(source, VeloChatXCustomMessage.INCORRECT_COMMAND_ARGUMENTS);
            helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.BAN_LIST_COMMAND_FORMAT, source));
            return false;
        }
        List<BanEntry> entries = playerService.listActiveBans();
        if (entries.isEmpty()) {
            helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.BAN_LIST_EMPTY, source));
            return true;
        }
        helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.BAN_LIST_TITLE, source, entries.size()));
        for (BanEntry entry : entries) {
            String remaining = entry.status().permanent()
                    ? PERMANENT_MARK
                    : BanDuration.format(entry.status().remaining());
            helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.BAN_LIST_ENTRY, source,
                    entry.playerName(), remaining));
        }
        return true;
    }

    private boolean unban(CommandSource source, String[] args) {
        if (!helper.checkArgs(source, args, 2, 2)) {
            helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.UNBAN_COMMAND_FORMAT, source));
            return false;
        }
        String targetName = args[1];
        Optional<UUID> targetUuid = playerService.findPlayerUuidByName(targetName);
        if (targetUuid.isEmpty()) {
            helper.sendError(source, VeloChatXCustomMessage.FAIL_FIND_PLAYER, targetName);
            return false;
        }
        String displayName = playerService.getPlayerName(targetUuid.get()).orElse(targetName);
        if (!playerService.unbanPlayer(targetUuid.get())) {
            helper.sendError(source, VeloChatXSystemMessage.UNBAN_NOT_BANNED, displayName);
            return false;
        }
        helper.sendSuccess(source, VeloChatXSystemMessage.UNBAN_SUCCESS, displayName);
        return true;
    }

    /**
     * Suggestions for target names and ban duration presets.
     */
    public List<String> tabComplete(CommandSource source, String[] args) {
        if (args.length == 2 && "ban".equalsIgnoreCase(args[0])) {
            String prefix = args[1] == null ? "" : args[1].toLowerCase(Locale.ROOT);
            List<String> candidates = new ArrayList<>();
            candidates.add("list");
            candidates.addAll(helper.getPlayerNamesExcluding(source));
            return candidates.stream()
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .toList();
        }
        if (args.length == 2 && "unban".equalsIgnoreCase(args[0])) {
            String prefix = args[1] == null ? "" : args[1].toLowerCase(Locale.ROOT);
            return helper.getPlayerNamesExcluding(source).stream()
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .toList();
        }
        if (args.length == 3 && "ban".equalsIgnoreCase(args[0])
                && !"list".equalsIgnoreCase(args[1])) {
            String prefix = args[2] == null ? "" : args[2].toLowerCase(Locale.ROOT);
            return DURATION_SUGGESTIONS.stream()
                    .filter(value -> value.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .toList();
        }
        return List.of();
    }
}

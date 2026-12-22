package cn.nitrowater.velochatx.commands;

import cn.nitrowater.velochatx.domain.player.BanDuration;
import cn.nitrowater.velochatx.domain.player.BanEntry;
import cn.nitrowater.velochatx.domain.player.BanStatus;
import cn.nitrowater.velochatx.domain.player.PlayerService;
import cn.nitrowater.velochatx.domain.shared.CommandHelper;
import cn.nitrowater.velochatx.domain.shared.VeloChatXCustomMessage;
import cn.nitrowater.velochatx.domain.shared.VeloChatXSystemMessage;
import cn.nitrowater.waterapi.domain.message.MessageService;
import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.shared.common.WColor;
import cn.nitrowater.waterapi.domain.spi.CommandSource;
import cn.nitrowater.waterapi.domain.spi.PlayerActionService;

import java.time.Duration;
import java.util.ArrayList;
import java.util.IllegalFormatException;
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
    private final PlayerActionService actionService;
    private final MessageService messageService;

    public BanCommandHandler(PlayerService playerService, CommandHelper helper,
                             PlayerActionService actionService, MessageService messageService) {
        this.playerService = playerService;
        this.helper = helper;
        this.actionService = actionService;
        this.messageService = messageService;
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
        UUID uuid = targetUuid.get();
        String displayName = playerService.getPlayerName(uuid).orElse(targetName);
        Optional<BanStatus> existing = playerService.getBanStatus(uuid);
        if (existing.isPresent() && existing.get().permanent()) {
            // A temporary/stacking ban never downgrades an existing permanent ban.
            helper.sendSuccess(source, VeloChatXSystemMessage.BAN_PERMANENT_SUCCESS, displayName);
            return true;
        }
        if (duration == null) {
            playerService.banPlayerPermanently(uuid);
            helper.sendSuccess(source, VeloChatXSystemMessage.BAN_PERMANENT_SUCCESS, displayName);
            notifyTarget(displayName, null);
            return true;
        }
        if (existing.isPresent()) {
            Duration total = existing.get().remaining().plus(duration);
            playerService.banPlayer(uuid, total);
            helper.sendSuccess(source, VeloChatXSystemMessage.BAN_EXTENDED_SUCCESS, displayName,
                    BanDuration.format(duration), BanDuration.format(total));
            notifyTarget(displayName, total);
            return true;
        }
        playerService.banPlayer(uuid, duration);
        helper.sendSuccess(source, VeloChatXSystemMessage.BAN_SUCCESS,
                displayName, BanDuration.format(duration));
        notifyTarget(displayName, duration);
        return true;
    }

    /**
     * Tell the target directly when they are online; offline players see the same
     * {@code banned-message} / {@code banned-permanent-message} once on their next login.
     * Chat attempts while banned are blocked silently.
     */
    private void notifyTarget(String displayName, Duration duration) {
        if (actionService == null || messageService == null) {
            return;
        }
        Optional<UPlayer> target = helper.getPlayer(displayName);
        if (target.isEmpty()) {
            return;
        }
        UPlayer player = target.get();
        VeloChatXCustomMessage template = duration == null
                ? VeloChatXCustomMessage.BANNED_PERMANENT
                : VeloChatXCustomMessage.BANNED;
        String message = player.getEffectiveLocale()
                .map(locale -> messageService.getMessage(template.getKey(), locale.getLanguage()))
                .orElseGet(() -> messageService.getMessage(template.getKey()));
        if (duration != null) {
            try {
                message = String.format(message, BanDuration.format(duration));
            } catch (IllegalFormatException ignored) {
                // Keep the raw template if an admin customized it without %s.
            }
        }
        actionService.sendMessage(player, message, WColor.RED);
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
        notifyUnbanned(displayName);
        return true;
    }

    /**
     * Tell the target directly when they are online that the ban has been lifted.
     */
    private void notifyUnbanned(String displayName) {
        if (actionService == null || messageService == null) {
            return;
        }
        Optional<UPlayer> target = helper.getPlayer(displayName);
        if (target.isEmpty()) {
            return;
        }
        UPlayer player = target.get();
        String message = player.getEffectiveLocale()
                .map(locale -> messageService.getMessage(
                        VeloChatXCustomMessage.UNBANNED.getKey(), locale.getLanguage()))
                .orElseGet(() -> messageService.getMessage(VeloChatXCustomMessage.UNBANNED.getKey()));
        actionService.sendMessage(player, message, WColor.GREEN);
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
            List<String> candidates = new ArrayList<>();
            playerService.listActiveBans().forEach(entry -> candidates.add(entry.playerName()));
            for (String name : helper.getPlayerNamesExcluding(source)) {
                if (!candidates.contains(name)) {
                    candidates.add(name);
                }
            }
            return candidates.stream()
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

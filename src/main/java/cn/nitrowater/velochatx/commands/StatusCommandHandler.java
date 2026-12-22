package cn.nitrowater.velochatx.commands;

import cn.nitrowater.velochatx.domain.shared.BindingDiagnostics;
import cn.nitrowater.velochatx.domain.shared.CommandHelper;
import cn.nitrowater.velochatx.domain.shared.StatusSnapshot;
import cn.nitrowater.velochatx.domain.shared.VeloChatXOperations;
import cn.nitrowater.velochatx.domain.shared.VeloChatXSystemMessage;
import cn.nitrowater.waterapi.domain.spi.CommandHandler;
import cn.nitrowater.waterapi.domain.spi.CommandSource;

import java.util.List;
import java.util.Map;

/**
 * Handles {@code /velochatx status}: server/channel/broadcast totals and binding diagnostics.
 */
public class StatusCommandHandler implements CommandHandler {

    private final VeloChatXOperations operations;
    private final CommandHelper helper;

    public StatusCommandHandler(VeloChatXOperations operations, CommandHelper helper) {
        this.operations = operations;
        this.helper = helper;
    }

    @Override
    public boolean execute(CommandSource source, String[] args) {
        StatusSnapshot snapshot = operations.statusSnapshot();

        helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.STATUS_COMMAND_TITLE, source));
        // "Online" means registered in Velocity (not liveness); registeredCount includes UNBOUND ids.
        helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.STATUS_SERVER_LINE, source,
                snapshot.getServerBound(), snapshot.getServerOnline(), snapshot.getServerOffline(),
                snapshot.getRegisteredServers().size()));
        helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.STATUS_CHANNEL_LINE, source,
                snapshot.getChannelCount()));
        helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.STATUS_BROADCAST_LINE, source,
                snapshot.getBroadcastMessageTotal(),
                snapshot.getBroadcastGlobalMessages(),
                snapshot.getBroadcastLocaleMessages()));
        // Binding states: BOUND (declared+registered), UNBOUND (registered only), PHANTOM (declared only).
        Map<String, String> states = snapshot.getBindingStates();
        helper.sendInfo(source, helper.getMessage(
                VeloChatXSystemMessage.STATUS_BINDING_TITLE, source, states.size()));
        states.forEach((name, state) -> helper.sendInfo(source, helper.getMessage(
                VeloChatXSystemMessage.STATUS_BINDING_ENTRY, source, name, switch (state) {
                    case "BOUND" -> "§a" + state;
                    case "UNBOUND" -> "§e" + state;
                    case "PHANTOM" -> "§c" + state;
                    default -> state;
                })));
        List<BindingDiagnostics.Issue> issues = operations.bindingIssues();
        long warnings = issues.stream()
                .filter(issue -> issue.severity() == BindingDiagnostics.Severity.WARNING)
                .count();
        if (issues.isEmpty()) {
            helper.sendInfo(source, helper.getMessage(VeloChatXSystemMessage.BINDING_CHECK_OK, source));
        } else {
            helper.sendInfo(source, helper.getMessage(
                    VeloChatXSystemMessage.STATUS_BINDING_ISSUES, source, issues.size(), warnings));
            for (BindingDiagnostics.Issue issue : issues) {
                helper.sendInfo(source, helper.getMessage(issue.template(), source, issue.args()));
            }
        }
        return true;
    }

    @Override
    public List<String> tabComplete(CommandSource source, String[] args) {
        return List.of();
    }
}

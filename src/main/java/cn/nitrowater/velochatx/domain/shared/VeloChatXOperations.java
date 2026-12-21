package cn.nitrowater.velochatx.domain.shared;

import cn.nitrowater.velochatx.domain.channel.Channel;
import cn.nitrowater.velochatx.domain.channel.ChannelService;
import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.model.WProxyServer;
import cn.nitrowater.waterapi.domain.spi.PlayerActionService;

import java.util.List;

/**
 * Plugin operations shared by in-game commands and remote RPC actions.
 * <p>
 * Commands own localized chat rendering; remote RPC owns JSON serialization and transport.
 * Both read and mutate the same domain services through this facade so behavior cannot drift
 * when a command or RPC is extended.
 * </p>
 */
public final class VeloChatXOperations {

    private final DiagnosticsService diagnostics;
    private final ChannelService channels;
    private final WProxyServer proxy;
    private final PlayerActionService actions;
    private final Runnable reloadAction;

    public VeloChatXOperations(DiagnosticsService diagnostics,
                               ChannelService channels,
                               WProxyServer proxy,
                               PlayerActionService actions,
                               Runnable reloadAction) {
        this.diagnostics = diagnostics;
        this.channels = channels;
        this.proxy = proxy;
        this.actions = actions;
        this.reloadAction = reloadAction;
    }

    /**
     * Current declared/registered servers, channels and broadcast counts.
     */
    public StatusSnapshot statusSnapshot() {
        return diagnostics.snapshot();
    }

    /**
     * Current server/channel binding problems.
     */
    public List<BindingDiagnostics.Issue> bindingIssues() {
        return diagnostics.analyzeBindings();
    }

    /**
     * All loaded channels.
     */
    public List<Channel> allChannels() {
        return channels.getAllChannels();
    }

    /**
     * Number of players currently connected to the proxy.
     */
    public int onlinePlayerCount() {
        return proxy.getAllOnlinePlayers().size();
    }

    /**
     * Login names of online players, capped at {@code limit}.
     */
    public List<String> onlinePlayerNames(int limit) {
        if (limit <= 0) {
            return List.of();
        }
        return proxy.getAllOnlinePlayers().stream()
                .map(UPlayer::getLoginName)
                .limit(limit)
                .toList();
    }

    /**
     * Broadcast a non-empty message to every online player.
     */
    public void broadcastToAll(String message) {
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("broadcast requires a non-empty message");
        }
        actions.broadcastToAll(message);
    }

    /**
     * Reload every configuration source managed by the kernel and reschedule tasks.
     */
    public void reloadAll() {
        reloadAction.run();
    }
}

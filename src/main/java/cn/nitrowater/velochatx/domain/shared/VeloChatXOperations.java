package cn.nitrowater.velochatx.domain.shared;

import cn.nitrowater.velochatx.domain.channel.Channel;
import cn.nitrowater.velochatx.domain.channel.ChannelService;

import java.util.List;

/**
 * Read-only plugin operations shared by in-game commands.
 * <p>
 * Commands read the same domain services through this facade so behavior cannot drift.
 * </p>
 */
public final class VeloChatXOperations {

    private final DiagnosticsService diagnostics;
    private final ChannelService channels;

    public VeloChatXOperations(DiagnosticsService diagnostics,
                               ChannelService channels) {
        this.diagnostics = diagnostics;
        this.channels = channels;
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

}

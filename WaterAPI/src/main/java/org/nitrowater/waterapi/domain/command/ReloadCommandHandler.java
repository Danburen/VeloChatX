package org.nitrowater.waterapi.domain.command;

import org.nitrowater.waterapi.domain.kernel.Kernel;
import org.nitrowater.waterapi.domain.shared.common.KernelMessage;
import org.nitrowater.waterapi.domain.spi.CommandHandler;
import org.nitrowater.waterapi.domain.spi.CommandSource;

import java.io.IOException;

/**
 * Generic, platform-agnostic reload command: {@code /<cmd> reload}.
 * <p>Reloads every managed config file and then runs the plugin-registered reload hooks, so a
 * plugin can re-schedule tasks that depend on config values (e.g. the broadcast interval).</p>
 *
 * @since 2.1.0
 * @author Danburen
 */
public class ReloadCommandHandler implements CommandHandler {

    private final Kernel kernel;

    public ReloadCommandHandler(Kernel kernel) {
        this.kernel = kernel;
    }

    /** {@code /<cmd> reload} */
    @Override
    public boolean execute(CommandSource source, String[] args) {
        try {
            kernel.reloadAll();
            source.sendMessage(kernel.getPluginMessageService()
                    .getPluginMessage(KernelMessage.PLUGIN_RELOAD_COMPLETED_MESSAGE));
            return true;
        } catch (IOException e) {
            kernel.getLoggerService().warning("Failed to reload plugin: " + e.getMessage());
            source.sendMessage(kernel.getPluginMessageService()
                    .getPluginMessage(KernelMessage.ERROR_RELOAD_MESSAGE, commandLabel()));
            return false;
        }
    }

    private String commandLabel() {
        CommandManager commands = kernel.getCommandManager();
        return commands == null ? "" : commands.getCommandLabel();
    }
}

package org.nitrowater.waterapi.domain.command;

import lombok.Getter;
import org.nitrowater.waterapi.domain.kernel.Kernel;
import org.nitrowater.waterapi.domain.shared.common.KernelMessage;
import org.nitrowater.waterapi.domain.spi.CommandHandler;
import org.nitrowater.waterapi.domain.spi.CommandNode;
import org.nitrowater.waterapi.domain.spi.CommandRegistrar;
import org.nitrowater.waterapi.domain.spi.CommandSource;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Owns the plugin's command identity and dispatches plugin-specific and generic subcommands.
 *
 * <p>Generic subcommands ({@code config} / {@code reload}) operate on the
 * kernel's config registry, so they live here instead of being re-implemented by every
 * plugin. The permission node is supplied by the plugin because permission conventions
 * differ per platform.</p>
 *
 * @since 2.1.0
 * @author Danburen
 */
public class CommandManager {

    /** A generic subcommand together with the permissions required to run it (any-of). */
    private record Generic(List<String> permissions, CommandHandler handler) {
    }

    private final Kernel kernel;
    private final CommandRegistrar registrar;
    @Getter
    private final String commandName;
    @Getter
    private final List<String> commandAliases;
    private final Map<String, Generic> genericCommands = new LinkedHashMap<>();

    public CommandManager(Kernel kernel, CommandRegistrar registrar,
                          String commandName, List<String> commandAliases) {
        this.kernel = kernel;
        this.registrar = registrar;
        this.commandName = commandName;
        this.commandAliases = commandAliases == null ? List.of() : List.copyOf(commandAliases);
    }

    /** Command label used in user-facing hints, e.g. {@code /velochatx}. */
    public String getCommandLabel() {
        return "/" + commandName;
    }


    /**
     * Register a command with any-of permission requirements.
     *
     * @param name        command name
     * @param handler     command handler
     * @param permissions accepted permission nodes (any-of; empty = unrestricted)
     * @param aliases     command aliases
     * @since 2.1.0
     */
    public void register(String name, CommandHandler handler, List<String> permissions, List<String> aliases) {
        registrar.register(name, handler, permissions, aliases);
    }

    /**
     * Register a command tree from the root node itself: root name and root permission are
     * derived from the node ({@link CommandNode#getName()} / {@link CommandNode#getPermission()}).
     *
     * @param root    root node of the tree
     * @param aliases root aliases
     * @since 2.1.0
     */
    public void registerTree(CommandNode root, List<String> aliases) {
        registrar.registerTree(root, aliases);
    }


    /**
     * Register a generic subcommand with any-of permission requirements.
     *
     * @param name        subcommand name
     * @param permissions accepted permission nodes (any-of; empty = unrestricted)
     * @param handler     handler receiving the full argument array
     * @since 2.1.0
     */
    public void registerGeneric(String name, List<String> permissions, CommandHandler handler) {
        if (name == null || handler == null) {
            return;
        }
        genericCommands.put(name.toLowerCase(),
                new Generic(permissions == null ? List.of() : List.copyOf(permissions), handler));
    }

    /** Names of all generic subcommands, in registration order. */
    public List<String> getGenericNames() {
        return List.copyOf(genericCommands.keySet());
    }

    /**
     * Whether the source may run the named generic subcommand (any-of permission check).
     * Unknown names are never permitted.
     *
     * @param source     command source
     * @param subCommand generic subcommand name
     * @return {@code true} when the subcommand exists and the source holds at least one node
     * @since 2.1.0
     */
    public boolean permits(CommandSource source, String subCommand) {
        Generic generic = genericCommands.get(subCommand == null ? null : subCommand.toLowerCase());
        return generic != null && source.hasAnyPermission(generic.permissions());
    }

    /**
     * Execute a generic subcommand, checking its permissions first (any-of).
     *
     * @param source     command source
     * @param subCommand subcommand name
     * @param args       full argument array (subcommand at index 0)
     * @return {@code true} when the subcommand was handled (including a permission denial)
     */
    public boolean executeGeneric(CommandSource source, String subCommand, String[] args) {
        Generic generic = genericCommands.get(subCommand == null ? null : subCommand.toLowerCase());
        if (generic == null) {
            return false;
        }
        if (!permits(source, subCommand)) {
            source.sendMessage(kernel.getPluginMessageService()
                    .getPluginMessage(KernelMessage.NO_PERMISSION_MESSAGE));
            return true;
        }
        generic.handler().execute(source, args);
        return true;
    }
}

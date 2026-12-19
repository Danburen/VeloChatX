package org.nitrowater.waterapi.domain.infra.bukkit.adapter;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.nitrowater.waterapi.domain.spi.CommandHandler;
import org.nitrowater.waterapi.domain.spi.CommandNode;
import org.nitrowater.waterapi.domain.spi.CommandRegistrar;
import org.nitrowater.waterapi.domain.spi.CommandSource;
import org.nitrowater.waterapi.plugin.bukkit.BukkitPlugin;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Bukkit implementation of {@link CommandRegistrar}.
 * <p>
 * Registration strategy:
 * <ol>
 *   <li>If the command is declared in {@code plugin.yml}, bind the executor and
 *       tab-completer to the existing {@link PluginCommand}.</li>
 *   <li>Otherwise register a dynamic {@link Command} through
 *       {@link org.bukkit.Server#getCommandMap()} so the command works without
 *       a {@code plugin.yml} declaration.</li>
 * </ol>
 * The actual logic is always delegated to the platform-agnostic
 * {@link CommandHandler} via {@link BukkitCommandSource}.
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 * @see CommandRegistrar
 * @see BukkitCommandSource
 */
public class BukkitCommandRegistrar implements CommandRegistrar {

    private final BukkitPlugin plugin;
    private final CommandMap commandMap;
    private final Map<String, Command> registeredCommands = new HashMap<>();

    /**
     * Create a new BukkitCommandRegistrar.
     *
     * @param plugin the owning Bukkit plugin
     */
    public BukkitCommandRegistrar(BukkitPlugin plugin) {
        this.plugin = plugin;
        this.commandMap = plugin.getServer().getCommandMap();
    }

    @Override
    public void register(String alias, CommandHandler handler, List<String> permissions, List<String> aliases) {
        List<String> effective = permissions == null ? List.of() : permissions;
        DelegatingExecutor executor = new DelegatingExecutor(handler);

        // Prefer a command declared in plugin.yml, if present.
        PluginCommand pluginCommand = plugin.getCommand(alias);
        if (pluginCommand != null) {
            pluginCommand.setExecutor(executor);
            pluginCommand.setTabCompleter(executor);
            // Bukkit's plugin.yml permission is a single node: only set it when unambiguous;
            // with several accepted nodes the handler's own any-of check enforces access.
            if (effective.size() == 1) {
                pluginCommand.setPermission(effective.get(0));
            }
            registeredCommands.put(alias, pluginCommand);
            return;
        }

        // Fall back to dynamic registration through the CommandMap.
        DynamicCommand dynamicCommand = new DynamicCommand(alias, handler, effective, aliases);
        commandMap.register(plugin.getName().toLowerCase(Locale.ROOT), dynamicCommand);
        registeredCommands.put(alias, dynamicCommand);
    }

    /**
     * Get the commands registered by this registrar.
     *
     * @return an immutable view of alias to registered command
     */
    public Map<String, Command> getRegisteredCommands() {
        return Map.copyOf(registeredCommands);
    }

    /**
     * Register a command tree with a degraded strategy.
     * <p>Bukkit has no permission-filtered command tree, so the tree is flattened: the root
     * command is registered and {@link TreeDispatcher} walks the tree by the first argument,
     * enforcing {@code permission} / {@code playerOnly} and filtering tab completion.</p>
     */
    @Override
    public void registerTree(String rootName, List<String> aliases, CommandNode root, String rootPermission) {
        register(rootName, new TreeDispatcher(root, rootPermission),
                rootPermission == null ? List.of() : List.of(rootPermission), aliases);
    }

    /**
     * Flattens a {@link CommandNode} tree into a single string-dispatching handler.
     * <p>Tab completion walks past the first argument via {@link CommandNode#complete}, so the
     * second and later tokens reach the leaf handler instead of returning an empty list.</p>
     */
    private static final class TreeDispatcher implements CommandHandler {

        private final CommandNode root;
        private final String rootPermission;

        private TreeDispatcher(CommandNode root, String rootPermission) {
            this.root = root;
            this.rootPermission = rootPermission;
        }

        @Override
        public boolean execute(CommandSource source, String[] args) {
            if (rootPermission != null && !source.hasPermission(rootPermission)) {
                return false;
            }
            CommandNode node = args.length == 0 ? root : root.getChild(args[0]);
            if (node == null) {
                node = root;
            }
            if (!node.equals(root)) {
                if (!source.hasAnyPermission(node.getPermissions())) {
                    return false;
                }
                if (node.isPlayerOnly() && !source.isPlayer()) {
                    return false;
                }
            }
            CommandHandler handler = node.getHandler();
            return handler != null && handler.execute(source, args);
        }

        @Override
        public List<String> tabComplete(CommandSource source, String[] args) {
            return CommandNode.complete(root, rootPermission, source, args);
        }
    }

    /**
     * Adapter that bridges Bukkit's executor/completer to a {@link CommandHandler}.
     */
    private static final class DelegatingExecutor implements CommandExecutor, TabCompleter {

        private final CommandHandler handler;

        private DelegatingExecutor(CommandHandler handler) {
            this.handler = handler;
        }

        @Override
        public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                                 @NotNull String label, @NotNull String[] args) {
            return handler.execute(new BukkitCommandSource(sender), args);
        }

        @Override
        public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                    @NotNull String alias, @NotNull String[] args) {
            return handler.tabComplete(new BukkitCommandSource(sender), args);
        }
    }

    /**
     * Dynamically registered command used when no {@code plugin.yml} entry exists.
     * Access is decided by an any-of permission list (empty = unrestricted).
     */
    private static final class DynamicCommand extends Command {

        private final CommandHandler handler;
        private final List<String> permissions;

        private DynamicCommand(String name, CommandHandler handler, List<String> permissions, List<String> aliases) {
            super(name, "", "/" + name, aliases);
            this.handler = handler;
            this.permissions = permissions == null ? List.of() : permissions;
            if (this.permissions.size() == 1) {
                setPermission(this.permissions.get(0));
            }
        }

        @Override
        public boolean testPermission(CommandSender target) {
            // Any-of: holding at least one accepted node grants access; empty = unrestricted.
            return CommandSource.anyOf(permissions, target::hasPermission);
        }

        @Override
        public boolean execute(@NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String[] args) {
            return handler.execute(new BukkitCommandSource(sender), args);
        }

        @Override
        public @NotNull List<String> tabComplete(@NotNull CommandSender sender, @NotNull String alias,
                                                 @NotNull String[] args) {
            return handler.tabComplete(new BukkitCommandSource(sender), args);
        }
    }
}

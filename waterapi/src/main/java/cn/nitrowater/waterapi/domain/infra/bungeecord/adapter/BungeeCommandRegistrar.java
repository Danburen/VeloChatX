package cn.nitrowater.waterapi.domain.infra.bungeecord.adapter;

import cn.nitrowater.waterapi.domain.spi.CommandHandler;
import cn.nitrowater.waterapi.domain.spi.CommandNode;
import cn.nitrowater.waterapi.domain.spi.CommandRegistrar;
import cn.nitrowater.waterapi.domain.spi.CommandSource;
import cn.nitrowater.waterapi.utils.render.TextRenderService;
import net.md_5.bungee.api.CommandSender;
import net.md_5.bungee.api.ProxyServer;
import net.md_5.bungee.api.plugin.Command;
import net.md_5.bungee.api.plugin.TabExecutor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * BungeeCord implementation of {@link CommandRegistrar}.
 * <p>BungeeCord has no permission-filtered command tree API, so trees are flattened into a
 * root {@link Command} that walks the tree by the first argument, mirroring the Bukkit
 * adapter.</p>
 *
 * @since 2.2.2
 * @author Danburen
 */
public class BungeeCommandRegistrar implements CommandRegistrar {

    private final net.md_5.bungee.api.plugin.Plugin plugin;
    private final ProxyServer proxyServer;
    private final TextRenderService<String> textRenderService;
    private final Map<String, Command> registeredCommands = new HashMap<>();

    public BungeeCommandRegistrar(net.md_5.bungee.api.plugin.Plugin plugin, ProxyServer proxyServer) {
        this(plugin, proxyServer, TextRenderService.legacy());
    }

    public BungeeCommandRegistrar(net.md_5.bungee.api.plugin.Plugin plugin, ProxyServer proxyServer,
                                  TextRenderService<String> textRenderService) {
        this.plugin = plugin;
        this.proxyServer = proxyServer;
        this.textRenderService = textRenderService == null ? TextRenderService.legacy() : textRenderService;
    }

    @Override
    public void register(String alias, CommandHandler handler, List<String> permissions, List<String> aliases) {
        List<String> effective = permissions == null ? List.of() : permissions;
        BungeeCommand command = new BungeeCommand(alias, aliases, handler, effective, textRenderService);
        proxyServer.getPluginManager().registerCommand(plugin, command);
        registeredCommands.put(alias, command);
    }

    @Override
    public void registerTree(String rootName, List<String> aliases, CommandNode root, String rootPermission) {
        List<String> permissions = rootPermission == null ? List.of() : List.of(rootPermission);
        register(rootName, new TreeDispatcher(root, rootPermission), permissions, aliases);
    }

    public Map<String, Command> getRegisteredCommands() {
        return Map.copyOf(registeredCommands);
    }

    private static final class BungeeCommand extends Command implements TabExecutor {

        private final CommandHandler handler;
        private final List<String> permissions;
        private final TextRenderService<String> textRenderService;

        private BungeeCommand(String name, List<String> aliases, CommandHandler handler,
                              List<String> permissions, TextRenderService<String> textRenderService) {
            super(name, null, aliases == null ? new String[0] : aliases.toArray(new String[0]));
            this.handler = handler;
            this.permissions = permissions == null ? List.of() : permissions;
            this.textRenderService = textRenderService;
        }

        @Override
        public void execute(CommandSender sender, String[] args) {
            handler.execute(new BungeeCommandSource(sender, textRenderService), args);
        }

        @Override
        public boolean hasPermission(CommandSender sender) {
            return new BungeeCommandSource(sender, textRenderService).hasAnyPermission(permissions);
        }

        @Override
        public Iterable<String> onTabComplete(CommandSender sender, String[] args) {
            List<String> result = handler.tabComplete(
                    new BungeeCommandSource(sender, textRenderService), args);
            return result == null ? List.of() : new ArrayList<>(result);
        }
    }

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
}

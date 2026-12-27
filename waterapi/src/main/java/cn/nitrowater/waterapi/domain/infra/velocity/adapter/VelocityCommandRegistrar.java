package cn.nitrowater.waterapi.domain.infra.velocity.adapter;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.velocitypowered.api.command.BrigadierCommand;
import com.velocitypowered.api.command.CommandManager;
import com.velocitypowered.api.command.CommandMeta;
import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.ProxyServer;
import cn.nitrowater.waterapi.domain.spi.CommandHandler;
import cn.nitrowater.waterapi.domain.spi.CommandNode;
import cn.nitrowater.waterapi.domain.spi.CommandRegistrar;
import cn.nitrowater.waterapi.domain.spi.CommandSource;
import cn.nitrowater.waterapi.utils.render.ComponentTextRenderService;
import cn.nitrowater.waterapi.utils.render.TextRenderService;
import net.kyori.adventure.text.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Velocity implementation of {@link CommandRegistrar}.
 * <p>
 * Registers commands using Velocity's native CommandManager API.
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 */
public class VelocityCommandRegistrar implements CommandRegistrar {

    private final ProxyServer proxyServer;
    private final TextRenderService<Component> textRenderService;

    /**
     * Create a new VelocityCommandRegistrar.
     *
     * @param proxyServer the Velocity proxy server
     */
    public VelocityCommandRegistrar(ProxyServer proxyServer) {
        this(proxyServer, new ComponentTextRenderService(null));
    }

    public VelocityCommandRegistrar(ProxyServer proxyServer,
                                    TextRenderService<Component> textRenderService) {
        this.proxyServer = proxyServer;
        this.textRenderService = textRenderService == null
                ? new ComponentTextRenderService(null)
                : textRenderService;
    }

    @Override
    public void register(String alias, CommandHandler handler, List<String> permissions, List<String> aliases) {
        registerInternal(alias, handler, permissions == null ? List.of() : permissions,
                aliases.toArray(new String[0]));
    }

    private void registerInternal(String alias, CommandHandler handler, List<String> permissions, String[] aliases) {
        CommandManager commandManager = proxyServer.getCommandManager();

        CommandMeta meta = commandManager.metaBuilder(alias)
                .aliases(aliases)
                .build();

        SimpleCommand simpleCommand = new SimpleCommand() {
            @Override
            public void execute(Invocation invocation) {
                CommandSource source = new VelocityCommandSource(invocation.source(), textRenderService);
                handler.execute(source, invocation.arguments());
            }

            @Override
            public List<String> suggest(Invocation invocation) {
                CommandSource source = new VelocityCommandSource(invocation.source(), textRenderService);
                return handler.tabComplete(source, invocation.arguments());
            }

            @Override
            public boolean hasPermission(Invocation invocation) {
                // Any-of: holding at least one accepted node grants access.
                return CommandSource.anyOf(permissions, invocation.source()::hasPermission);
            }
        };

        commandManager.register(meta, simpleCommand);
    }

    /**
     * Register a command tree as a Velocity {@link BrigadierCommand}.
     * <p>
     * Every node's {@code permission} becomes a Brigadier {@code requires(...)} predicate, so a
     * source that lacks the permission never sees the node in its client command tree. Leaf
     * executors receive the arguments after the root command (the subcommand is at index 0),
     * matching {@link CommandHandler#execute(CommandSource, String[])}.</p>
     *
     * <p>Leaf nodes also get a greedy trailing argument: without it Brigadier rejects any input
     * past the literal ({@code /vcx config update all} never reaches the handler) and has nothing
     * to suggest for the second and later tokens. The greedy node delegates both execution and
     * suggestions back to the same {@link CommandHandler}.</p>
     */
    @Override
    public void registerTree(String rootName, List<String> aliases, CommandNode root, String rootPermission) {
        CommandManager commandManager = proxyServer.getCommandManager();
        CommandMeta meta = commandManager.metaBuilder(rootName)
                .aliases(aliases == null ? new String[0] : aliases.toArray(new String[0]))
                .build();
        commandManager.register(meta, new BrigadierCommand(buildNode(root,
                rootPermission == null ? List.of() : List.of(rootPermission))));
    }

    private LiteralCommandNode<com.velocitypowered.api.command.CommandSource> buildNode(CommandNode node,
                                                                                         List<String> inheritedPermissions) {
        // Any-of: the node's own list wins; otherwise inherit the ancestor list.
        List<String> permissions = node.getPermissions().isEmpty()
                ? (inheritedPermissions == null ? List.of() : inheritedPermissions)
                : node.getPermissions();
        LiteralArgumentBuilder<com.velocitypowered.api.command.CommandSource> builder =
                LiteralArgumentBuilder.literal(node.getName());
        if (!permissions.isEmpty()) {
            builder.requires(source -> CommandSource.anyOf(permissions, source::hasPermission));
        }
        for (CommandNode child : node.getChildren()) {
            builder.then(buildNode(child, List.of()));
        }
        CommandHandler handler = node.getHandler();
        if (handler != null) {
            builder.executes(context -> {
                handler.execute(new VelocityCommandSource(context.getSource(), textRenderService), remainingArguments(context));
                return 1;
            });
            // Leaves have no literal children: accept (and suggest) a free-form tail so
            // multi-token subcommands parse and tab-complete past the first argument.
            if (node.getChildren().isEmpty()) {
                builder.then(trailingArgument(handler));
            }
        }
        return builder.build();
    }

    /**
     * Greedy tail under a leaf literal: executes the handler with the full remaining input and
     * suggests via {@link CommandHandler#tabComplete(CommandSource, String[])}, anchored to the
     * final token so only that token is replaced in the client.
     */
    private RequiredArgumentBuilder<com.velocitypowered.api.command.CommandSource, String> trailingArgument(
            CommandHandler handler) {
        return RequiredArgumentBuilder
                .<com.velocitypowered.api.command.CommandSource, String>argument("args",
                        StringArgumentType.greedyString())
                .suggests((context, builder) -> suggestTail(handler, context, builder))
                .executes(context -> {
                    handler.execute(new VelocityCommandSource(context.getSource(), textRenderService), remainingArguments(context));
                    return 1;
                });
    }

    /** Delegate completion to the leaf handler; anchor suggestions on the last whitespace token. */
    private CompletableFuture<Suggestions> suggestTail(
            CommandHandler handler,
            CommandContext<com.velocitypowered.api.command.CommandSource> context,
            SuggestionsBuilder builder) {
        CommandSource source = new VelocityCommandSource(context.getSource(), textRenderService);
        String input = builder.getInput();
        String[] args = CommandNode.suggestionArgs(input);
        List<String> candidates = handler.tabComplete(source, args);
        // Replace only the final token: greedy `remaining` would swallow earlier tokens.
        int anchor = Math.max(builder.getInput().lastIndexOf(' ') + 1, builder.getStart());
        SuggestionsBuilder tail = builder.createOffset(anchor);
        String prefix = tail.getRemaining().toLowerCase(Locale.ROOT);
        if (candidates != null) {
            for (String candidate : candidates) {
                if (candidate != null && candidate.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    tail.suggest(candidate);
                }
            }
        }
        return tail.buildFuture();
    }

    /**
     * Extract the arguments after the root command token from a Brigadier context.
     * <p>The tree only uses literal nodes, so the raw input is the simplest reliable source:
     * {@code "/vcx config reload all"} yields {@code ["config", "reload", "all"]}.</p>
     */
    private static String[] remainingArguments(CommandContext<com.velocitypowered.api.command.CommandSource> context) {
        String input = context.getInput() == null ? "" : context.getInput().trim();
        if (input.isEmpty()) {
            return new String[0];
        }
        String[] tokens = input.split("\\s+");
        return tokens.length <= 1 ? new String[0] : Arrays.copyOfRange(tokens, 1, tokens.length);
    }
}

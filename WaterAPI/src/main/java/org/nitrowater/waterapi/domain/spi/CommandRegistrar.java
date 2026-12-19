package org.nitrowater.waterapi.domain.spi;

import org.nitrowater.waterapi.domain.shared.service.Service;

import java.util.List;

/**
 * Platform-agnostic command registrar interface.
 * <p>
 * Provides a unified way to registerWithPerm commands across different
 * server platforms (Velocity, Bukkit, BungeeCord).
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 * @see CommandHandler
 * @see CommandSource
 */
public interface CommandRegistrar extends Service {

    /**
     * Register a command with any-of permission requirements: a source holding
     * <b>at least one</b> of the listed nodes may use it. An empty (or {@code null})
     * list registers an unrestricted command.
     *
     * @param alias       the primary command alias
     * @param handler     the command handler
     * @param permissions the accepted permission nodes (any-of)
     * @param aliases     additional command aliases
     * @since 2.1.0
     */
    void register(String alias, CommandHandler handler, List<String> permissions, List<String> aliases);

    /**
     * Register a command tree, so the platform can expose the subcommands according to the
     * caller's permissions (e.g. Velocity renders Brigadier {@code requires(...)} predicates and
     * the client only sees the nodes it may use).
     * <p>
     * The default implementation rejects trees; platforms that support them override this.</p>
     *
     * @param rootName       the root command name
     * @param aliases        additional root aliases
     * @param root           the root node of the tree
     * @param rootPermission permission required to see the root itself, or {@code null}
     */
    default void registerTree(String rootName, List<String> aliases, CommandNode root, String rootPermission) {
        throw new UnsupportedOperationException(
                "Command trees are not supported by " + getClass().getName());
    }

    /**
     * Register a command tree from the root node itself: the root name and root permission
     * are derived from {@link CommandNode#getName()} and {@link CommandNode#getPermission()}.
     * <p>
     * Equivalent to {@link #registerTree(String, List, CommandNode, String)} with
     * {@code root.getName()} and {@code root.getPermission()} (which is {@code null} for an
     * unrestricted node).</p>
     *
     * @param root    the root node of the tree
     * @param aliases additional root aliases
     * @since 2.1.0
     */
    default void registerTree(CommandNode root, List<String> aliases) {
        registerTree(root.getName(), aliases, root, root.getPermission());
    }
}

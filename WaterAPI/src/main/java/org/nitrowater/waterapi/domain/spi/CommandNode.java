package org.nitrowater.waterapi.domain.spi;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Platform-agnostic command tree node.
 * <p>
 * A node is either a branch (only children, no executor) or a leaf (an executor that receives
 * the remaining arguments). The {@link #getPermissions() permissions} and {@link #isPlayerOnly()}
 * flags are rendered by each platform adapter: on Velocity they become Brigadier
 * {@code requires(...)} predicates, so a source lacking every listed permission never sees the
 * node in its client command tree.
 * </p>
 *
 * <p>The model intentionally uses permission <b>strings</b> (not a predicate) so it stays
 * platform-neutral and testable. Multiple permissions are evaluated <b>any-of</b>: a source
 * holding <em>at least one</em> of the listed nodes may see and use the node. An empty list
 * means the node is unrestricted.</p>
 *
 * @since 2.1.0
 * @author Danburen
 * @see CommandRegistrar#registerTree(String, List, CommandNode, String)
 */
public final class CommandNode {

    /**
     * Access tier of a subcommand, consumed by the executing handler to pick its dispatch
     * branch. Rendering/visibility stays governed by {@link #getPermissions()} (any-of) and
     * {@link #isPlayerOnly()} — this enum is metadata for handler-side dispatch only, so
     * platforms that do not know it keep working unchanged.
     *
     * <ul>
     *   <li>{@link #OPEN} — no access tier; the default when none is set.</li>
     *   <li>{@link #ADMIN} — admin-tier subcommand (e.g. config, reload, status).</li>
     *   <li>{@link #PLAYER} — player-tier subcommand (e.g. on, off, block, list).</li>
     * </ul>
     *
     * @since 2.1.0
     */
    public enum Access {
        OPEN,
        ADMIN,
        PLAYER
    }

    private final String name;
    private final List<String> permissions;
    private final boolean playerOnly;
    private final Access access;
    private final CommandHandler handler;
    private final List<CommandNode> children;

    private CommandNode(Builder builder) {
        this.name = Objects.requireNonNull(builder.name, "name");
        this.permissions = List.copyOf(builder.permissions);
        this.playerOnly = builder.playerOnly;
        this.access = builder.access == null ? Access.OPEN : builder.access;
        this.handler = builder.handler;
        this.children = List.copyOf(builder.children);
    }

    /**
     * Start building a node with the given literal name.
     *
     * @param name the literal subcommand name
     * @return a fresh builder
     */
    public static Builder builder(String name) {
        return new Builder(name);
    }

    /** The literal subcommand name. */
    public String getName() {
        return name;
    }

    /**
     * Required permission nodes (any-of), or an empty list when the node is unrestricted.
     *
     * @since 2.1.0
     */
    public List<String> getPermissions() {
        return permissions;
    }

    /**
     * The first required permission node, or {@code null} when the node is unrestricted.
     * <p>Kept for callers that only need a representative node (logging, single-platform
     * adapters that cannot express any-of). Use {@link #getPermissions()} for authorization.</p>
     */
    public String getPermission() {
        return permissions.isEmpty() ? null : permissions.get(0);
    }

    /** Whether the node only makes sense for in-game players (hidden from console in help). */
    public boolean isPlayerOnly() {
        return playerOnly;
    }

    /**
     * Access tier consumed by the executing handler for dispatch, never {@code null}.
     * Defaults to {@link Access#OPEN} when none was set on the builder.
     *
     * @since 2.1.0
     */
    public Access getAccess() {
        return access;
    }

    /**
     * Direct child by literal name (case-insensitive), or {@code null} when absent.
     *
     * @param name literal child name
     * @return the matching direct child, or {@code null}
     * @since 2.1.0
     */
    public CommandNode getChild(String name) {
        return findChild(this, name);
    }

    /** Executor for a leaf node, or {@code null} for a branch. */
    public CommandHandler getHandler() {
        return handler;
    }

    /** Child nodes (empty for a leaf). */
    public List<CommandNode> getChildren() {
        return children;
    }

    /** Builder for {@link CommandNode}. */
    public static final class Builder {

        private final String name;
        private final List<String> permissions = new ArrayList<>();
        private boolean playerOnly;
        private Access access;
        private CommandHandler handler;
        private final List<CommandNode> children = new ArrayList<>();

        private Builder(String name) {
            this.name = name;
        }

        /** Set the accepted permission nodes (any-of). {@code null} entries are ignored. */
        public Builder permissions(List<String> permissions) {
            this.permissions.clear();
            if (permissions != null) {
                for (String permission : permissions) {
                    if (permission != null) {
                        this.permissions.add(permission);
                    }
                }
            }
            return this;
        }

        /** Set a single accepted permission node (clears any previously set nodes). */
        public Builder permission(String permission) {
            return permissions(permission == null ? List.of() : List.of(permission));
        }

        public Builder playerOnly(boolean playerOnly) {
            this.playerOnly = playerOnly;
            return this;
        }

        /**
         * Set the access tier consumed by the executing handler. {@code null} leaves the
         * default ({@link Access#OPEN}) in place.
         *
         * @since 2.1.0
         */
        public Builder access(Access access) {
            this.access = access;
            return this;
        }

        public Builder executor(CommandHandler handler) {
            this.handler = handler;
            return this;
        }

        public Builder child(CommandNode child) {
            this.children.add(Objects.requireNonNull(child, "child"));
            return this;
        }

        public Builder children(List<CommandNode> nodes) {
            this.children.addAll(nodes);
            return this;
        }

        public CommandNode build() {
            return new CommandNode(this);
        }
    }

    /**
     * Platform-neutral tab completion over a command tree.
     * <p>
     * Depth 1 completes the visible root children. Deeper input resolves the child named by
     * {@code args[0]} and delegates to its {@link CommandHandler#tabComplete(CommandSource, String[])
     * tabComplete} with the <b>full</b> argument array (subcommand at index 0), then filters by the
     * final, possibly partial, token. This is the single implementation shared by the Bukkit tree
     * dispatcher; the Velocity adapter feeds the same contract from Brigadier.</p>
     *
     * @param root           root of the registered tree
     * @param rootPermission permission required to see the root itself, or {@code null}
     * @param source         command source performing the completion
     * @param args           tokens so far, including the in-progress final token
     * @return suggestions for the final token (never {@code null})
     */
    public static List<String> complete(CommandNode root, String rootPermission,
                                        CommandSource source, String[] args) {
        Objects.requireNonNull(root, "root");
        Objects.requireNonNull(source, "source");
        if (rootPermission != null && !source.hasPermission(rootPermission)) {
            return List.of();
        }
        if (args == null || args.length == 0) {
            return filterByLastToken(visibleChildNames(root, source), "");
        }
        if (args.length == 1) {
            return filterByLastToken(visibleChildNames(root, source), args[0]);
        }
        CommandNode node = findChild(root, args[0]);
        if (node == null || !node.isVisible(source)) {
            return List.of();
        }
        CommandHandler handler = node.getHandler() != null ? node.getHandler() : root.getHandler();
        if (handler == null) {
            return List.of();
        }
        List<String> candidates = handler.tabComplete(source, args);
        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }
        return filterByLastToken(candidates, args[args.length - 1]);
    }

    /**
     * Split raw command input into the handler argument array used for suggestion.
     * <p>Drops the root command token and keeps a trailing empty token when the input ends with
     * whitespace, so {@code "/velochatx config "} becomes {@code ["config", ""]} and the handler
     * sees the in-progress final argument.</p>
     *
     * @param input raw Brigadier / platform command input, with or without a leading {@code /}
     * @return handler-style arguments (subcommand at index 0)
     */
    public static String[] suggestionArgs(String input) {
        if (input == null || input.isEmpty()) {
            return new String[0];
        }
        String raw = input.charAt(0) == '/' ? input.substring(1) : input;
        boolean trailingSpace = isWhitespace(raw.charAt(raw.length() - 1));
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return new String[0];
        }
        String[] tokens = trimmed.split("\\s+");
        if (tokens.length == 1) {
            // Only the root command token: a trailing space means an empty first argument.
            return trailingSpace ? new String[] {""} : new String[0];
        }
        String[] args = Arrays.copyOfRange(tokens, 1, tokens.length);
        if (trailingSpace && !args[args.length - 1].isEmpty()) {
            args = Arrays.copyOf(args, args.length + 1);
            args[args.length - 1] = "";
        }
        return args;
    }

    /** Visible root child names, or empty when the node has no children. */
    private static List<String> visibleChildNames(CommandNode root, CommandSource source) {
        List<String> names = new ArrayList<>();
        for (CommandNode child : root.getChildren()) {
            if (child.isVisible(source)) {
                names.add(child.getName());
            }
        }
        return names;
    }

    /** Find a direct child by literal name (case-insensitive), or {@code null}. */
    private static CommandNode findChild(CommandNode parent, String name) {
        for (CommandNode child : parent.getChildren()) {
            if (child.getName().equalsIgnoreCase(name)) {
                return child;
            }
        }
        return null;
    }

    /**
     * Whether {@code source} may see and use this node: player-only nodes are hidden from the
     * console, and at least one of the any-of permissions must be held.
     *
     * @param source command source to test
     * @return {@code true} when the node is visible to this source
     * @since 2.1.0
     */
    public boolean isVisible(CommandSource source) {
        if (playerOnly && !source.isPlayer()) {
            return false;
        }
        return source.hasAnyPermission(permissions);
    }

    /** Keep candidates that start with the given token (case-insensitive). */
    private static List<String> filterByLastToken(List<String> candidates, String token) {
        String prefix = token == null ? "" : token.toLowerCase(Locale.ROOT);
        return candidates.stream()
                .filter(name -> name != null && name.toLowerCase(Locale.ROOT).startsWith(prefix))
                .toList();
    }

    private static boolean isWhitespace(char c) {
        return c == ' ' || c == '\t' || c == '\n' || c == '\r' || c == '\f';
    }
}

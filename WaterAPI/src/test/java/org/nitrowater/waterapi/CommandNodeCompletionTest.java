package org.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.domain.spi.CommandHandler;
import org.nitrowater.waterapi.domain.spi.CommandNode;
import org.nitrowater.waterapi.domain.spi.CommandSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards multi-level tree completion ({@code args.length >= 2}) and suggestion input splitting —
 * the two paths that previously returned empty from the second token onward.
 */
class CommandNodeCompletionTest {

    private static final CommandHandler CONFIG_HANDLER = new CommandHandler() {
        @Override
        public boolean execute(CommandSource source, String[] args) {
            return true;
        }

        @Override
        public List<String> tabComplete(CommandSource source, String[] args) {
            if (args.length < 2) {
                return List.of("help", "config");
            }
            return switch (args.length) {
                case 2 -> List.of("reload", "update", "diff", "migration");
                case 3 -> List.of("config", "message", "broadcast", "all");
                case 4 -> List.of("--dry-run");
                default -> List.of();
            };
        }
    };

    private static CommandNode tree() {
        CommandNode.Builder root = CommandNode.builder("velochatx");
        root.child(CommandNode.builder("help")
                .executor((source, args) -> true)
                .build());
        root.child(CommandNode.builder("config")
                .permission("velochatx.admin")
                .executor(CONFIG_HANDLER)
                .build());
        root.child(CommandNode.builder("on")
                .playerOnly(true)
                .executor((source, args) -> true)
                .build());
        return root.build();
    }

    private static CommandSource source(boolean admin, boolean player) {
        return new CommandSource() {
            @Override
            public String getName() {
                return "tester";
            }

            @Override
            public Optional<UUID> getUniqueId() {
                return player ? Optional.of(new UUID(1, 2)) : Optional.empty();
            }

            @Override
            public boolean isPlayer() {
                return player;
            }

            @Override
            public Optional<Locale> getLocale() {
                return Optional.empty();
            }

            @Override
            public void sendMessage(String message) {
            }

            @Override
            public void sendComponent(Object component) {
            }

            @Override
            public boolean hasPermission(String permission) {
                if (permission == null || permission.isEmpty()) {
                    return true;
                }
                if ("velochatx.admin".equals(permission)) {
                    return admin;
                }
                // Test-only root permission: never granted.
                if ("missing.node".equals(permission)) {
                    return false;
                }
                return true;
            }

            @Override
            public <T> T toNative() {
                return null;
            }
        };
    }

    @Test
    void completesSecondTokenInsteadOfReturningEmpty() {
        CommandNode root = tree();
        CommandSource admin = source(true, true);

        // Regression: the Bukkit TreeDispatcher used to bail out at args.length > 1.
        List<String> actions = CommandNode.complete(root, null, admin, new String[] {"config", ""});
        assertEquals(Arrays.asList("reload", "update", "diff", "migration"), actions);
    }

    @Test
    void completesThirdTokenConfigTargetIncludingAll() {
        List<String> targets = CommandNode.complete(tree(), null, source(true, true),
                new String[] {"config", "update", ""});
        assertTrue(targets.contains("all"), "all must be suggested as a config target: " + targets);
        assertTrue(targets.contains("config"));
    }

    @Test
    void completesFourthTokenDryRunFlag() {
        List<String> flags = CommandNode.complete(tree(), null, source(true, true),
                new String[] {"config", "migration", "all", ""});
        assertEquals(List.of("--dry-run"), flags);
    }

    @Test
    void filtersFinalTokenCaseInsensitively() {
        List<String> filtered = CommandNode.complete(tree(), null, source(true, true),
                new String[] {"config", "up"});
        assertEquals(List.of("update"), filtered);
    }

    @Test
    void hidesPermissionAndPlayerOnlyNodes() {
        CommandNode root = tree();

        // Non-admin never sees permission-gated `config`.
        assertTrue(CommandNode.complete(root, null, source(false, true), new String[] {"conf"}).isEmpty());

        // Admin sees it with prefix filter.
        assertEquals(List.of("config"),
                CommandNode.complete(root, null, source(true, true), new String[] {"conf"}));

        // Console never sees player-only `on`.
        List<String> asConsole = CommandNode.complete(root, null, source(true, false), new String[] {""});
        assertTrue(asConsole.contains("help"));
        assertTrue(asConsole.contains("config"));
        assertTrue(!asConsole.contains("on"), "player-only node must be hidden from console: " + asConsole);
    }

    @Test
    void rejectsCompletionWithoutRootPermission() {
        List<String> none = CommandNode.complete(tree(), "missing.node", source(true, true),
                new String[] {"config", ""});
        assertTrue(none.isEmpty());
    }

    @Test
    void returnsEmptyForUnknownSubcommand() {
        List<String> none = CommandNode.complete(tree(), null, source(true, true),
                new String[] {"nope", ""});
        assertTrue(none.isEmpty());
    }

    @Test
    void suggestionArgsDropsRootAndKeepsTrailingEmptyToken() {
        assertArrayEquals(new String[] {"config", ""},
                CommandNode.suggestionArgs("velochatx config "));
        assertArrayEquals(new String[] {"config", "up"},
                CommandNode.suggestionArgs("velochatx config up"));
        assertArrayEquals(new String[] {"config", "update", "all"},
                CommandNode.suggestionArgs("/velochatx config update all"));
        assertArrayEquals(new String[] {""},
                CommandNode.suggestionArgs("velochatx "));
        assertArrayEquals(new String[0],
                CommandNode.suggestionArgs("velochatx"));
        assertArrayEquals(new String[0],
                CommandNode.suggestionArgs(""));
        assertArrayEquals(new String[0],
                CommandNode.suggestionArgs(null));
    }

    @Test
    void leafHandlerReceivesFullArgumentArray() {
        List<String[]> captured = new ArrayList<>();
        CommandHandler recording = new CommandHandler() {
            @Override
            public boolean execute(CommandSource source, String[] args) {
                captured.add(args);
                return true;
            }

            @Override
            public List<String> tabComplete(CommandSource source, String[] args) {
                captured.add(args);
                return List.of("update");
            }
        };
        CommandNode root = CommandNode.builder("velochatx")
                .child(CommandNode.builder("config").executor(recording).build())
                .build();

        CommandNode.complete(root, null, source(true, true), new String[] {"config", "update", ""});
        assertEquals(1, captured.size());
        assertArrayEquals(new String[] {"config", "update", ""}, captured.get(0));
    }

    @Test
    void visibleChildNamesUsesCaseInsensitivePrefix() {
        List<String> names = CommandNode.complete(tree(), null, source(true, true),
                new String[] {"CON"});
        assertEquals(List.of("config"), names);
    }

    @Test
    void emptyArgsSuggestEveryVisibleRootChild() {
        Set<String> expected = Set.of("help", "config", "on");
        CommandSource adminPlayer = source(true, true);
        assertEquals(expected, Set.copyOf(CommandNode.complete(tree(), null, adminPlayer, new String[0])));

        // Non-admin player: config stays hidden by permission.
        assertEquals(Set.of("help", "on"),
                Set.copyOf(CommandNode.complete(tree(), null, source(false, true), new String[0])));
    }

    @Test
    void visibleWhenAnyListedPermissionHeld() {
        // source() grants everything except "velochatx.admin" (when !admin) and "missing.node",
        // so the listed nodes below are the only ones that can gate visibility.
        CommandNode root = CommandNode.builder("velochatx")
                .child(CommandNode.builder("status")
                        .permissions(List.of("missing.node", "velochatx.admin"))
                        .executor((source, args) -> true)
                        .build())
                .child(CommandNode.builder("noop")
                        .permissions(List.of("missing.node"))
                        .executor((source, args) -> true)
                        .build())
                .build();

        // Admin holds the second listed node → any-of passes, node visible.
        assertEquals(List.of("status"),
                CommandNode.complete(root, null, source(true, true), new String[] {""}));

        // Non-admin holds neither listed node → hidden; "noop" (no granted node) hidden too.
        assertEquals(List.of(),
                CommandNode.complete(root, null, source(false, true), new String[] {""}));
    }
}

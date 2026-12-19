package org.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.domain.spi.CommandNode;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards the platform-agnostic command tree model used by the Velocity Brigadier adapter.
 */
class CommandNodeTest {

    @Test
    void builderKeepsNamePermissionChildrenAndExecutor() {
        CommandNode leaf = CommandNode.builder("status")
                .permission("velochatx.admin")
                .playerOnly(true)
                .executor((source, args) -> true)
                .build();

        assertEquals("status", leaf.getName());
        assertEquals("velochatx.admin", leaf.getPermission());
        assertTrue(leaf.isPlayerOnly());
        assertNotNull(leaf.getHandler());
        assertTrue(leaf.getChildren().isEmpty());

        CommandNode root = CommandNode.builder("velochatx").child(leaf).build();
        assertEquals(1, root.getChildren().size());
        assertEquals("status", root.getChildren().get(0).getName());
        assertNull(root.getHandler());
        assertNull(root.getPermission());
        assertFalse(root.isPlayerOnly());
    }

    @Test
    void childrenListIsImmutable() {
        CommandNode root = CommandNode.builder("vcx")
                .child(CommandNode.builder("help").build())
                .build();

        assertThrows(UnsupportedOperationException.class,
                () -> root.getChildren().add(CommandNode.builder("x").build()));
    }

    @Test
    void permissionListIsAnyOfAndFirstNodeIsCompatRepresentative() {
        CommandNode leaf = CommandNode.builder("status")
                .permissions(List.of("velochatx.admin.status", "velochatx.admin"))
                .build();

        assertEquals(List.of("velochatx.admin.status", "velochatx.admin"), leaf.getPermissions());
        // getPermission() keeps returning the first node for single-platform callers.
        assertEquals("velochatx.admin.status", leaf.getPermission());

        // Single-node builder funnels into the list model.
        CommandNode single = CommandNode.builder("vcmsg")
                .permission("velochatx.player")
                .build();
        assertEquals(List.of("velochatx.player"), single.getPermissions());

        // Unrestricted node: empty list, null representative.
        CommandNode open = CommandNode.builder("help").build();
        assertTrue(open.getPermissions().isEmpty());
        assertNull(open.getPermission());
    }

    @Test
    void accessDefaultsToOpenAndRoundTripsExplicitTiers() {
        // Unset access resolves to OPEN (never null).
        assertEquals(CommandNode.Access.OPEN, CommandNode.builder("help").build().getAccess());
        assertEquals(CommandNode.Access.OPEN,
                CommandNode.builder("velochatx")
                        .child(CommandNode.builder("status").build())
                        .build().getAccess());

        // Explicit tiers round-trip.
        assertEquals(CommandNode.Access.ADMIN,
                CommandNode.builder("status").access(CommandNode.Access.ADMIN).build().getAccess());
        assertEquals(CommandNode.Access.PLAYER,
                CommandNode.builder("on").access(CommandNode.Access.PLAYER).build().getAccess());
        assertEquals(CommandNode.Access.OPEN,
                CommandNode.builder("help").access(CommandNode.Access.OPEN).build().getAccess());
    }

    @Test
    void getChildFindsDirectChildCaseInsensitivelyOrReturnsNull() {
        CommandNode root = CommandNode.builder("velochatx")
                .child(CommandNode.builder("status").build())
                .child(CommandNode.builder("on").build())
                .build();

        assertNotNull(root.getChild("status"));
        assertEquals("on", root.getChild("ON").getName());
        assertNull(root.getChild("missing"));
        assertNull(root.getChild(null));
    }
}

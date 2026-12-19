package org.nitrowater.waterapi.domain.shared.permission;

import java.util.ArrayList;
import java.util.List;

/**
 * Tree-shaped builder for dotted permission node paths.
 * <p>
 * The tree's {@code base} is registered once (typically the plugin id, e.g.
 * {@code velochatx}); every {@link #node(String)} appends one path segment, where the
 * segment is the permission's {@code name} (e.g. {@code admin}, {@code status}).
 * {@link #build()} joins the tree position into the final node string.
 * </p>
 *
 * <p>Instances are immutable: {@link #node(String)} returns a new builder, so any node can
 * branch into several children without shared mutable state — the builder itself forms the
 * tree:</p>
 *
 * <pre>{@code
 * PermissionBuilder base = PermissionBuilder.base("velochatx");
 * String admin = base.node("admin").build();                     // velochatx.admin
 * String status = base.node("admin").node("status").build();     // velochatx.admin.status
 * String mention = base.node("player").node("mention").build();  // velochatx.player.mention
 * }</pre>
 *
 * @since 2.1.0
 * @author Danburen
 */
public final class PermissionBuilder {

    private final String base;
    private final List<String> segments;

    private PermissionBuilder(String base, List<String> segments) {
        this.base = base;
        this.segments = segments;
    }

    /**
     * Start a tree rooted at {@code base} (e.g. {@code velochatx}).
     *
     * @param base the root segment; must not be blank or contain whitespace
     * @return the root builder
     * @throws IllegalArgumentException when {@code base} is blank or contains whitespace
     */
    public static PermissionBuilder base(String base) {
        return new PermissionBuilder(validate(base), List.of());
    }

    /**
     * Append one path segment (this node's permission name) as a child node.
     *
     * @param segment the child segment; must not be blank or contain whitespace
     * @return a new builder positioned at the child node
     * @throws IllegalArgumentException when {@code segment} is blank or contains whitespace
     */
    public PermissionBuilder node(String segment) {
        String child = validate(segment);
        List<String> next = new ArrayList<>(segments.size() + 1);
        next.addAll(segments);
        next.add(child);
        return new PermissionBuilder(base, List.copyOf(next));
    }

    /**
     * @return the full dotted permission path from the base to this node
     * (e.g. {@code velochatx.admin.status}); the base alone when no node was appended
     */
    public String build() {
        if (segments.isEmpty()) {
            return base;
        }
        return base + "." + String.join(".", segments);
    }

    @Override
    public String toString() {
        return build();
    }

    private static String validate(String segment) {
        if (segment == null || segment.isBlank()) {
            throw new IllegalArgumentException("Permission segment must not be blank");
        }
        String trimmed = segment.trim();
        for (int i = 0; i < trimmed.length(); i++) {
            if (Character.isWhitespace(trimmed.charAt(i))) {
                throw new IllegalArgumentException(
                        "Permission segment must not contain whitespace: '" + segment + "'");
            }
        }
        return trimmed;
    }
}

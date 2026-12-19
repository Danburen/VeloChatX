package org.nitrowater.waterapi.domain.spi;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Platform-agnostic command source wrapper.
 * <p>
 * Wraps platform-specific command senders (Velocity CommandSource,
 * Bukkit CommandSender) into a unified interface.
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 */
public interface CommandSource {

    /**
     * Get the display name of this command source.
     *
     * @return the display name
     */
    String getName();

    /**
     * Get the UUID of this command source.
     * Returns empty for console sources.
     *
     * @return the UUID, empty for console
     */
    Optional<UUID> getUniqueId();

    /**
     * Check if this source is a player (not console).
     *
     * @return true if this is a player source
     */
    boolean isPlayer();

    /**
     * Get the locale of this command source.
     *
     * @return the locale, empty if unavailable
     */
    Optional<Locale> getLocale();

    /**
     * Send a message to this source.
     * <p>
     * Color codes (§) in the message will be automatically parsed
     * into Adventure Components.
     * </p>
     *
     * @param message the message with optional color codes
     */
    void sendMessage(String message);

    /**
     * Send a platform-native component to this source.
     * <p>
     * The component should be a platform-native type (e.g., Adventure Component
     * for Velocity, Bukkit Component for Bukkit).
     * </p>
     *
     * @param component the platform-native component
     */
    void sendComponent(Object component);

    /**
     * Check if this source has a specific permission.
     *
     * @param permission the permission node
     * @return true if the source has the permission
     */
    boolean hasPermission(String permission);

    /**
     * Check if this source holds at least one of the given permissions (any-of).
     * <p>
     * An empty or {@code null} list is treated as unrestricted and returns {@code true};
     * {@code null} entries inside the list are skipped. This is the single shared
     * evaluation of an any-of permission list, so every call site agrees on the semantics.
     * </p>
     *
     * @param permissions accepted permission nodes (any-of)
     * @return true when the list is empty or this source holds at least one node
     * @since 2.1.0
     */
    default boolean hasAnyPermission(List<String> permissions) {
        return anyOf(permissions, this::hasPermission);
    }

    /**
     * Evaluate an any-of permission list against an arbitrary permission probe.
     * <p>
     * Shared by call sites whose permission check is not (or not yet) reachable through a
     * {@link CommandSource} — e.g. platform-native senders — so the empty-list and
     * {@code null}-entry rules stay in one place.
     * </p>
     *
     * @param permissions   accepted permission nodes (any-of; may be {@code null})
     * @param hasPermission probe answering whether one node is held
     * @return true when the list is empty or the probe accepts at least one node
     * @since 2.1.0
     */
    static boolean anyOf(List<String> permissions, Predicate<String> hasPermission) {
        if (permissions == null || permissions.isEmpty()) {
            return true;
        }
        for (String node : permissions) {
            if (node != null && hasPermission.test(node)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Get the underlying platform-native object.
     *
     * @param <T> the native type
     * @return the native object
     */
    <T> T toNative();
}

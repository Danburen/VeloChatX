package org.nitrowater.waterapi.domain.infra.velocity.adapter;

import org.nitrowater.waterapi.domain.model.UPlayer;
import org.nitrowater.waterapi.domain.spi.PermissionService;

import java.util.Optional;

/**
 * Safe wrapper for {@link VelocityPermissionService}.
 * <p>
 * If LuckPerms is not installed, all methods return empty Optional.
 * This allows the plugin to work without LuckPerms dependency.
 */
public class SafePermissionService implements PermissionService {

    private final PermissionService delegate;

    public SafePermissionService() {
        this.delegate = createDelegate();
    }

    private PermissionService createDelegate() {
        try {
            // The LuckPerms API classes are a compile-time dependency, so Class.forName
            // usually succeeds even when the LuckPerms plugin is NOT installed.
            // The real failure happens inside LuckPermsProvider.get() (IllegalStateException),
            // so we must catch broadly here.
            Class.forName("net.luckperms.api.LuckPermsProvider");
            return new VelocityPermissionService();
        } catch (Throwable e) {
            // LuckPerms not installed / not loaded, return no-op implementation
            return new NoOpPermissionService();
        }
    }

    @Override
    public Optional<String> getPrefix(UPlayer player) {
        return delegate.getPrefix(player);
    }

    @Override
    public Optional<String> getSuffix(UPlayer player) {
        return delegate.getSuffix(player);
    }

    @Override
    public Optional<String> getGroup(UPlayer player) {
        return delegate.getGroup(player);
    }

    @Override
    public Optional<String> getGroupDisplay(UPlayer player) {
        return delegate.getGroupDisplay(player);
    }

    /**
     * No-op implementation when LuckPerms is not available.
     */
    private static class NoOpPermissionService implements PermissionService {
        @Override
        public Optional<String> getPrefix(UPlayer player) {
            return Optional.empty();
        }

        @Override
        public Optional<String> getSuffix(UPlayer player) {
            return Optional.empty();
        }

        @Override
        public Optional<String> getGroup(UPlayer player) {
            return Optional.empty();
        }
    }
}

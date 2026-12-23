package cn.nitrowater.waterapi.domain.infra.bungeecord.adapter;

import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.spi.PermissionService;

import java.util.Optional;

/**
 * Safe wrapper for {@link BungeePermissionService}: falls back to empty metadata when
 * LuckPerms is not installed.
 *
 * @since 2.2.2
 * @author Danburen
 */
public class BungeeSafePermissionService implements PermissionService {

    private final PermissionService delegate;

    public BungeeSafePermissionService() {
        this.delegate = createDelegate();
    }

    private PermissionService createDelegate() {
        try {
            Class.forName("net.luckperms.api.LuckPermsProvider");
            return new BungeePermissionService();
        } catch (Throwable e) {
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

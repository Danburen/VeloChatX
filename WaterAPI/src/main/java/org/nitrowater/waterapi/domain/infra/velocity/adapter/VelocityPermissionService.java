package org.nitrowater.waterapi.domain.infra.velocity.adapter;

import com.velocitypowered.api.proxy.Player;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import org.nitrowater.waterapi.domain.model.UPlayer;
import org.nitrowater.waterapi.domain.spi.PermissionService;

import java.util.Optional;

/**
 * Velocity implementation of {@link PermissionService} using LuckPerms.
 * <p>
 * If LuckPerms is not installed or value is null/empty, returns empty Optional.
 */
public class VelocityPermissionService implements PermissionService {

    private final LuckPerms luckPerms;

    public VelocityPermissionService() {
        this.luckPerms = LuckPermsProvider.get();
    }

    @Override
    public Optional<String> getPrefix(UPlayer player) {
        return getUser(player)
                .map(user -> user.getCachedData().getMetaData().getPrefix())
                .filter(prefix -> prefix != null && !prefix.isEmpty());
    }

    @Override
    public Optional<String> getSuffix(UPlayer player) {
        return getUser(player)
                .map(user -> user.getCachedData().getMetaData().getSuffix())
                .filter(suffix -> suffix != null && !suffix.isEmpty());
    }

    @Override
    public Optional<String> getGroup(UPlayer player) {
        return getUser(player)
                .map(user -> user.getPrimaryGroup())
                .filter(group -> group != null && !group.isEmpty());
    }

    @Override
    public Optional<String> getGroupDisplay(UPlayer player) {
        // Group.getDisplayName() is null when no display node/config rewrite is set,
        // so an empty Optional means "display not configured" (caller falls back to raw name).
        return getUser(player)
                .map(user -> luckPerms.getGroupManager().getGroup(user.getPrimaryGroup()))
                .map(group -> group.getDisplayName())
                .filter(display -> display != null && !display.isEmpty());
    }

    private Optional<User> getUser(UPlayer player) {
        Player nativePlayer = player.toNative();
        return Optional.ofNullable(luckPerms.getUserManager().getUser(nativePlayer.getUniqueId()));
    }
}

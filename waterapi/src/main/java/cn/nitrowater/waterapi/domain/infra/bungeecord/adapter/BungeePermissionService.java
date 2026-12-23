package cn.nitrowater.waterapi.domain.infra.bungeecord.adapter;

import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.spi.PermissionService;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;

import java.util.Optional;

/**
 * BungeeCord-side LuckPerms implementation of {@link PermissionService}.
 * <p>LuckPerms' API is platform-independent, so only the player UUID is needed.</p>
 *
 * @since 2.1.0
 * @author Danburen
 */
public class BungeePermissionService implements PermissionService {

    private final LuckPerms luckPerms;

    public BungeePermissionService() {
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
                .map(User::getPrimaryGroup)
                .filter(group -> group != null && !group.isEmpty());
    }

    @Override
    public Optional<String> getGroupDisplay(UPlayer player) {
        return getUser(player)
                .map(user -> luckPerms.getGroupManager().getGroup(user.getPrimaryGroup()))
                .map(group -> group.getDisplayName())
                .filter(display -> display != null && !display.isEmpty());
    }

    private Optional<User> getUser(UPlayer player) {
        return Optional.ofNullable(luckPerms.getUserManager().getUser(player.getUuid()));
    }
}

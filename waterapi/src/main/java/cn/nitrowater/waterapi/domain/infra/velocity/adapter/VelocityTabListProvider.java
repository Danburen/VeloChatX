package cn.nitrowater.waterapi.domain.infra.velocity.adapter;

import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.player.TabListEntry;
import net.kyori.adventure.text.Component;
import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.spi.TabListProvider;
import cn.nitrowater.waterapi.utils.MessageParser;

import java.util.UUID;

/**
 * Velocity implementation of {@link TabListProvider}.
 * <p>
 * This class wraps Velocity's native TabList API and provides a
 * platform-agnostic interface for TabList operations.
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 * @see TabListProvider
 * @see ProxyServer
 */
public class VelocityTabListProvider implements TabListProvider {

    private final ProxyServer proxyServer;

    /**
     * Create a new VelocityTabListProvider.
     *
     * @param proxyServer the Velocity proxy server
     */
    public VelocityTabListProvider(ProxyServer proxyServer) {
        this.proxyServer = proxyServer;
    }

    @Override
    public void sendHeaderAndFooter(UPlayer player, String header, String footer) {
        toNative(player).sendPlayerListHeaderAndFooter(
                MessageParser.parse(header), MessageParser.parse(footer));
    }

    @Override
    public void addEntry(UPlayer source, UPlayer target, String displayName) {
        Player nativeTarget = toNative(target);
        Component parsedName = MessageParser.parse(displayName);
        if (nativeTarget.getTabList().containsEntry(source.getUuid())) {
            // Refresh the existing entry instead of silently dropping the update, so a
            // player whose display name changed (e.g. switched server) is corrected too.
            nativeTarget.getTabList().getEntry(source.getUuid())
                    .ifPresent(entry -> entry.setDisplayName(parsedName));
            return;
        }

        nativeTarget.getTabList().addEntry(TabListEntry.builder()
                .profile(toNative(source).getGameProfile())
                .displayName(parsedName)
                .tabList(nativeTarget.getTabList())
                .build());
    }

    @Override
    public void removeEntry(UUID sourceUuid, UPlayer target) {
        toNative(target).getTabList().removeEntry(sourceUuid);
    }

    @Override
    public void updateDisplayName(UPlayer player, String displayName) {
        Component parsedName = MessageParser.parse(displayName);
        proxyServer.getAllPlayers().forEach(target -> {
           target.getTabList().getEntry(player.getUuid())
                   .ifPresent( entity ->
                           entity.setDisplayName(parsedName)
                   );
        });
    }

    /**
     * Convert UPlayer to Velocity's native Player.
     *
     * @param player the UPlayer instance
     * @return the native Velocity Player
     */
    private Player toNative(UPlayer player) {
        return player.toNative();
    }

    /**
     * Get the underlying Velocity ProxyServer.
     *
     * @return the ProxyServer instance
     */
    public ProxyServer getProxyServer() {
        return proxyServer;
    }
}

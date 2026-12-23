package cn.nitrowater.waterapi.domain.infra.bungeecord.adapter;

import cn.nitrowater.waterapi.domain.model.UServer;
import cn.nitrowater.waterapi.domain.model.WProxyServer;
import cn.nitrowater.waterapi.domain.spi.PlayerPlatformStrategy;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.connection.Server;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * BungeeCord implementation of {@link PlayerPlatformStrategy}.
 *
 * @since 2.1.0
 * @author Danburen
 */
public class BungeePlayerPlatformStrategy implements PlayerPlatformStrategy {

    @Override
    public UUID extractUuid(Object player) {
        return toNative(player).getUniqueId();
    }

    @Override
    public String extraLoginName(Object player) {
        return toNative(player).getName();
    }

    @Override
    public Locale extractLocale(Object nativePlayer) {
        return toNative(nativePlayer).getLocale();
    }

    @Override
    public Long getPlayerPing(Object nativePlayer) {
        return (long) toNative(nativePlayer).getPing();
    }

    @Override
    public Optional<UServer> getPlayerCurrentServer(Object nativePlayer, WProxyServer proxyServer) {
        Server server = toNative(nativePlayer).getServer();
        if (server == null || server.getInfo() == null) {
            return Optional.empty();
        }
        String name = server.getInfo().getName();
        return Optional.of(new UServer(name, name, proxyServer));
    }

    private ProxiedPlayer toNative(Object player) {
        return (ProxiedPlayer) player;
    }
}

package org.nitrowater.waterapi.domain.infra.velocity.adapter;

import org.nitrowater.waterapi.domain.model.UServer;
import org.nitrowater.waterapi.domain.model.WProxyServer;
import org.nitrowater.waterapi.domain.spi.PlayerPlatformStrategy;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

public class VelocityPlayerPlatformStrategy implements PlayerPlatformStrategy {
    public VelocityPlayerPlatformStrategy() {

    }
    @Override
    public UUID extractUuid(Object player) {
        return toNative(player).getUniqueId();
    }

    @Override
    public String extraLoginName(Object player) {
        return toNative(player).getUsername();
    }

    @Override
    public Locale extractLocale(Object nativePlayer) {
        return toNative(nativePlayer).getEffectiveLocale();
    }

    @Override
    public Long getPlayerPing(Object nativePlayer) {
        return toNative(nativePlayer).getPing();
    }

    @Override
    public Optional<UServer> getPlayerCurrentServer(Object nativePlayer, WProxyServer proxyServer) {
        return toNative(nativePlayer).getCurrentServer()
                .map(serverConnection -> new UServer(
                        serverConnection.getServerInfo().getName(),
                        serverConnection.getServerInfo().getName(),
                        proxyServer
                ));
    }

    private com.velocitypowered.api.proxy.Player toNative(Object player) {
        return ((com.velocitypowered.api.proxy.Player) player);
    }
}

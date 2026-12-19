package org.nitrowater.waterapi.domain.spi;

import org.jetbrains.annotations.Nullable;
import org.nitrowater.waterapi.domain.model.UServer;
import org.nitrowater.waterapi.domain.model.WProxyServer;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

public interface PlayerPlatformStrategy {
    /**
     * Extract a player's uuid from player
     *
     * @param player    player object
     * @return  uuid
     */
    UUID extractUuid(Object player);

    /**
     * Extract a player's login name
     *
     * @param player    player object
     * @return  player's login name
     */
    String extraLoginName(Object player);

    /**
     * Extra a player's locale
     *
     * @param nativePlayer  native player object
     * @return  player's locale
     */
    @Nullable Locale extractLocale(Object nativePlayer);

    /**
     * Gets the player's estimated ping in milliseconds.
     *
     * @return the player's ping or -1 if ping information is currently unknown
     */
    Long getPlayerPing(Object nativePlayer);

    /**
     * Return player current server, if the player is not online, this will return null
     *
     * @param nativePlayer  native player object
     * @param proxyServer   {@link WProxyServer} instance
     * @return {@link Optional} of {@link UServer}, empty if the player is not online
     */
    Optional<UServer> getPlayerCurrentServer(Object nativePlayer, WProxyServer proxyServer);
}

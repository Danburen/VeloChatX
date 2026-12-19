package org.nitrowater.waterapi.domain.model;

import lombok.Getter;
import org.nitrowater.waterapi.domain.spi.PlayerPlatformStrategy;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

public final class UPlayer implements Native {
    @Getter
    private final String loginName;
    @Getter
    private final UUID uuid;
    private final Locale locale;

    private final Object nativePlayer;

    private final PlayerPlatformStrategy playerPlatformStrategy;
    private final WProxyServer wProxyServer;

    public UPlayer(Object nativePlayer, PlayerPlatformStrategy strategy, WProxyServer wProxyServer){
        this.wProxyServer = wProxyServer;
        this.loginName = strategy.extraLoginName(nativePlayer);
        this.uuid = strategy.extractUuid(nativePlayer);
        this.locale = strategy.extractLocale(nativePlayer);
        this.nativePlayer = nativePlayer;
        this.playerPlatformStrategy = strategy;
    }


    @Override
    @SuppressWarnings("unchecked")
    public <T> T toNative() {
        return (T) nativePlayer;
    }

    /**
     * Return player current server, if the player is not online, this will return null
     * 
     * @see PlayerPlatformStrategy#getPlayerCurrentServer(Object, WProxyServer)
     * @return {@link Optional} of {@link UServer}, empty if the player is not online
     */
    public Optional<UServer> getCurrentServer() {
        return playerPlatformStrategy.getPlayerCurrentServer(
                this.nativePlayer,
                wProxyServer
        );
    }

    /**
     * Get the player's current client locale.
     * <p>
     * The value is read from the native player on every call: a {@link UPlayer} is cached at
     * login time, before the client sends its settings (including locale), so a snapshot taken
     * at construction is usually {@code null} and would pin every player to the fallback
     * language. The construction-time value is kept only as a last resort.
     * </p>
     *
     * @return the player's locale, or empty when it is still unknown
     */
    public Optional<Locale> getEffectiveLocale() {
        Locale current = playerPlatformStrategy.extractLocale(nativePlayer);
        return Optional.ofNullable(current != null ? current : locale);
    }

    /**
     * Gets the player's estimated ping in milliseconds.
     * @see PlayerPlatformStrategy#getPlayerPing(Object) 
     * @return the player's ping or -1 if ping information is currently unknown
     */
    public long getPing(){
        return playerPlatformStrategy.getPlayerPing(this.nativePlayer);
    }
}

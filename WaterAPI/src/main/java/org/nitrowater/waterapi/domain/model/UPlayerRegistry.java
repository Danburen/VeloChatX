package org.nitrowater.waterapi.domain.model;

import org.nitrowater.waterapi.domain.spi.PlayerPlatformStrategy;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class UPlayerRegistry {
    private final ConcurrentHashMap<UUID, UPlayer> cache = new ConcurrentHashMap<>();
    private final PlayerPlatformStrategy strategy;
    private final WProxyServer wProxyServer;

    public UPlayerRegistry(PlayerPlatformStrategy strategy, WProxyServer wProxyServer) {
        this.strategy = strategy;
        this.wProxyServer = wProxyServer;
    }

    /**
     * Get an uplayer
     * @param nativePlayer native player object
     * @return  {@link UPlayer} instance
     */
    public UPlayer getOrCreate(Object nativePlayer) {
        UUID uuid = strategy.extractUuid(nativePlayer);
        return cache.computeIfAbsent(uuid, k -> new UPlayer(nativePlayer, strategy, wProxyServer));
    }

    /**
     * Remove an uplayer instance
     * @param uuid  UUID of the player
     */
    public void remove(UUID uuid) {
        cache.remove(uuid);
    }

    /**
     * Clear all {@link UPlayer} instances
     */
    public void clear() {
        cache.clear();
    }

    /**
     * Get all Registered {@link UPlayer} instance counts
     * @return  {@link Integer} counts
     */
    public int size() {
        return cache.size();
    }
}

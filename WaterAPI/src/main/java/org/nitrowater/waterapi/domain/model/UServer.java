package org.nitrowater.waterapi.domain.model;

import lombok.Getter;
import lombok.Setter;
import org.nitrowater.waterapi.domain.model.meta.MetaInfoType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Represents a backend server connected to the proxy.
 * <p>
 * Supports extension via {@link MetaInfoType} for platform-specific data.
 * When a {@link WProxyServer} reference is provided, the player list will be
 * lazily fetched on each access to ensure consistency.
 * </p>
 */
@Getter
public final class UServer {

    private final String name;
    @Setter
    private String display;
    private final List<UPlayer> players;
    private final Map<MetaInfoType, Object> metaInfos = new ConcurrentHashMap<>();
    private final WProxyServer proxyServer;

    /**
     * Create a UServer with lazy loading support.
     * When proxyServer is provided, getPlayers() will always fetch fresh player list.
     *
     * @param name        server name
     * @param display     display name
     * @param proxyServer the proxy server reference for lazy loading
     */
    public UServer(String name, String display, WProxyServer proxyServer) {
        this.name = name;
        this.display = display;
        // Must be a mutable copy: getPlayers() refreshes this cache in place.
        this.players = new ArrayList<>(proxyServer.getServerCurrentUsers(name));
        this.proxyServer = proxyServer;
    }

    /**
     * Get the current player list.
     * If a WProxyServer reference is available, this will always return
     * the most up-to-date player list from the proxy server.
     * <p>Lazy fetch</p>
     *
     * @return list of currently connected players
     */
    public List<UPlayer> getPlayers() {
        if (proxyServer != null) {
            // Lazy load: always fetch fresh player list from proxy
            List<UPlayer> freshPlayers = proxyServer.getServerCurrentUsers(name);
            players.clear();
            players.addAll(freshPlayers);
            return freshPlayers;
        }
        return List.copyOf(players);
    }

    /**
     * Set a meta info value.
     *
     * @param type  meta info type
     * @param value meta info value
     */
    public void setMeta(MetaInfoType type, Object value) {
        metaInfos.put(type, value);
    }

    /**
     * Get a meta info value.
     *
     * @param type meta info type
     * @param <T>  expected value type
     * @return optional containing the value, empty if not set
     */
    @SuppressWarnings("unchecked")
    public <T> Optional<T> getMeta(MetaInfoType type) {
        return Optional.ofNullable((T) metaInfos.get(type));
    }

    /**
     * Check if a meta info is set.
     *
     * @param type meta info type
     * @return true if set
     */
    public boolean hasMeta(MetaInfoType type) {
        return metaInfos.containsKey(type);
    }

    /**
     * Remove a meta info value.
     *
     * @param type meta info type
     */
    public void removeMeta(MetaInfoType type) {
        metaInfos.remove(type);
    }

    /**
     * Servers are identified by {@link #name}: two instances with the same name
     * represent the same backend even when they were created by different lookups
     * (config reload, channel membership, broadcast targets). Instance identity
     * must never leak into membership checks such as {@code List.contains}.
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof UServer other)) return false;
        return name.equals(other.name);
    }

    @Override
    public int hashCode() {
        return name.hashCode();
    }
}

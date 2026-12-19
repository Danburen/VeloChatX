package org.nitrowater.waterapi.domain.model;

import java.io.Serializable;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A class represent a proxy server
 */
public interface WProxyServer extends Native {
    /**
     * Get all registered backend servers
     *
     * @return {@link List<UServer>} server list
     */
    List<UServer> getAllRegisteredServers();

    /**
     * Whether a server is registered
     * @param name string name
     * @return true if exists
     */
    boolean isServerRegistered(String name);

    /**
     * Get a server users
     * @param  serverName {@link String} server name
     * @return  {@link List<UPlayer>} player list
     */
    List<UPlayer> getServerCurrentUsers(String serverName);

    /**
     * Get all online players in proxy server
     * @return {@link List<UPlayer>} player list
     */
    List<UPlayer> getAllOnlinePlayers();

    /**
     * Get exists player
     *
     * @param playerUuid    UUID player uuid
     * @return              {@link Optional<UPlayer>} player, empty optional if player is offline or not exists
     */
    Optional<UPlayer> getPlayer(UUID playerUuid);

    /**
     * Get an exists player by name
     *
     * @param name  string player name
     * @return      {@link Optional<UPlayer>} player, empty optional if player is offline or not exists
     */
    Optional<UPlayer> getPlayer(String name);
}

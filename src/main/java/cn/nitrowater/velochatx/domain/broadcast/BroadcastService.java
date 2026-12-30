package cn.nitrowater.velochatx.domain.broadcast;

import cn.nitrowater.waterapi.domain.config.application.ConfigService;
import cn.nitrowater.waterapi.domain.config.application.SchemaProvider;
import cn.nitrowater.waterapi.domain.kernel.application.KernelConfigUpdateEvent;
import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.model.UServer;
import cn.nitrowater.waterapi.domain.shared.config.Config;
import cn.nitrowater.waterapi.domain.shared.service.ConfigurableService;
import cn.nitrowater.waterapi.domain.shared.service.EventListener;

import java.util.List;
import java.util.Optional;

/**
 * Service interface for broadcast message management.
 * <p>
 * Handles timed broadcast messages, global and locale broadcasts,
 * as well as player join/leave entry broadcasts.
 * </p>
 *
 * <p>Configuration is accessed via {@link #getConfig()} with {@link BroadcastConfigKey}:</p>
 * <pre>{@code
 * // Check if global broadcast enabled
 * boolean global = broadcastService.getConfig().get(BroadcastConfigKey.GLOBAL_ENABLED);
 *
 * // Get global broadcast
 * Optional<BroadcastModel> globalBct = broadcastService.getGlobalBroadcast();
 * }</pre>
 *
 * @author Danburen
 * @see BroadcastConfigKey
 * @see BroadcastModel
 * @since 2.1.0
 */
public interface BroadcastService extends SchemaProvider, ConfigurableService<BroadcastConfigKey>, ConfigService,
        EventListener<KernelConfigUpdateEvent> {

    /**
     * Get the global broadcast model.
     *
     * @return an Optional containing the global broadcast, empty if disabled
     */
    Optional<BroadcastModel> getGlobalBroadcast();

    /**
     * Get all locale (local) broadcasts.
     *
     * @return immutable list of locale broadcasts
     */
    List<BroadcastModel> getLocaleBroadcasts();

    /**
     * Get a locale broadcast by name.
     *
     * @param name the broadcast name
     * @return an Optional containing the broadcast, empty if not found
     */
    Optional<BroadcastModel> getLocaleBroadcast(String name);

    /**
     * Get all broadcasts (global + locale) for a specific server.
     *
     * @param serverName the server name
     * @return list of broadcasts targeting this server
     */
    List<BroadcastModel> getBroadcastsForServer(String serverName);

    /**
     * Get broadcast messages for a specific server.
     * <p>
     * Merges messages from all broadcasts (global + locale) targeting this server.
     * </p>
     *
     * @param serverName the server name
     * @return list of broadcast messages, or empty list if none
     */
    List<String> getMessages(String serverName);

    /**
     * Get the effective scheduled-broadcast prefix for a specific server.
     * <p>
     * Uses the last non-empty locale broadcast prefix, falling back to the global broadcast
     * prefix and then an empty prefix. Announcements never affect this value.
     * </p>
     *
     * @param serverName the server name
     * @return the prefix, or empty string if none
     */
    String getPrefix(String serverName);

    /**
     * Get the message count for a specific server.
     *
     * @param serverName the server name
     * @return message count
     */
    int getMessageCount(String serverName);

    /**
     * Deliver an immediate announcement using {@code announcement.prefix}.
     *
     * @param request validated announcement request
     * @return delivery status with the number of covered servers
     * @throws IllegalArgumentException when the message/target is invalid or the target does not exist
     */
    AnnouncementResult announce(AnnouncementRequest request);

    /**
     * Broadcast player join event (switch server).
     * <p>
     * Handles the join broadcast based on the entry-broadcast configuration.
     * Supports hierarchical broadcasting:
     * <ul>
     *   <li>Level 1 (highest): Player switches channel</li>
     *   <li>Level 2 (lowest): Player joins backend server</li>
     * </ul>
     * Note: Proxy join broadcast is handled by {@link #broadcastProxyJoin(UPlayer)}.
     * </p>
     *
     * @param player         the player who joined
     * @param currentServer  the server the player joined
     * @param previousServer the server the player left (null if first join)
     */
    void broadcastPlayerJoin(UPlayer player, UServer currentServer, UServer previousServer);

    /**
     * Broadcast player leave event (switch server).
     * <p>
     * Handles the leave broadcast based on the entry-broadcast configuration.
     * Supports hierarchical broadcasting:
     * <ul>
     *   <li>Level 1 (highest): Player switches channel</li>
     *   <li>Level 2 (lowest): Player leaves backend server</li>
     * </ul>
     * Note: Proxy leave broadcast is handled by {@link #broadcastProxyLeave(UPlayer)}.
     * </p>
     *
     * @param player         the player who left
     * @param previousServer the server the player left
     */
    void broadcastPlayerLeave(UPlayer player, UServer previousServer);

    /**
     * Broadcast player proxy join event.
     * <p>
     * Broadcasts to all online players (no server scope).
     * Used when player first joins the proxy (LoginEvent).
     * </p>
     *
     * @param player the player who joined
     */
    void broadcastProxyJoin(UPlayer player);

    /**
     * Broadcast player proxy leave event.
     * <p>
     * Broadcasts to all online players (no server scope).
     * Used when player disconnects from proxy (DisconnectEvent).
     * </p>
     *
     * @param player the player who left
     */
    void broadcastProxyLeave(UPlayer player);

    /**
     * Replace the broadcast configuration and reload all broadcast models.
     * <p>Used by {@code /velochatx reload broadcast}.</p>
     *
     * @param config the freshly loaded broadcast config
     */
    void updateConfig(Config config);
}

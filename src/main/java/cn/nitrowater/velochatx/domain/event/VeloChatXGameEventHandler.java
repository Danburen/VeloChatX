package cn.nitrowater.velochatx.domain.event;

import cn.nitrowater.velochatx.domain.event.player.PlayerJoinServerEvent;
import cn.nitrowater.velochatx.domain.event.player.PlayerPostConnectEvent;
import cn.nitrowater.waterapi.domain.event.GameEventHandler;

/**
 * VeloChatX game event handler.
 * Extends {@link GameEventHandler}
 * with Velocity-specific events.
 */
public interface VeloChatXGameEventHandler extends GameEventHandler {

    /**
     * Handle player join server event.
     *
     * @param event the join server event
     */
    default void onJoinServer(PlayerJoinServerEvent event) {
        // do nothing by default
    }

    /**
     * Handle player post-connect event, fired once the backend switch is complete.
     *
     * @param event the post-connect event
     */
    default void onPostConnect(PlayerPostConnectEvent event) {
        // do nothing by default
    }
}

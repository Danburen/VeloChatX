package org.nitrowater.velochatx.domain.event.player;

import lombok.Getter;
import org.nitrowater.waterapi.domain.event.GameEvent;
import org.nitrowater.waterapi.domain.model.UPlayer;

/**
 * Player post-connect event.
 * <p>
 * Fired after Velocity has finished switching the player to the target backend server:
 * the proxy-side tab list has been cleared and {@code Player#getCurrentServer()} already
 * reports the new server. This is the earliest point where tab-list updates for the
 * switching player are safe to apply.
 * </p>
 */
@Getter
public final class PlayerPostConnectEvent implements GameEvent {

    private final UPlayer player;

    public PlayerPostConnectEvent(UPlayer player) {
        this.player = player;
    }
}

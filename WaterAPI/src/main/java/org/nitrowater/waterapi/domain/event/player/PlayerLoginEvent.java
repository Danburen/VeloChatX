package org.nitrowater.waterapi.domain.event.player;

import lombok.Getter;
import org.nitrowater.waterapi.domain.event.GameEvent;
import org.nitrowater.waterapi.domain.model.UPlayer;

/**
 * Player login event.
 * Fired when a player logs in to the proxy.
 */
@Getter
public final class PlayerLoginEvent implements GameEvent {

    private final UPlayer player;

    public PlayerLoginEvent(UPlayer player) {
        this.player = player;
    }
}

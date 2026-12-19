package org.nitrowater.waterapi.domain.event.player;

import lombok.Getter;
import org.nitrowater.waterapi.domain.event.GameEvent;
import org.nitrowater.waterapi.domain.model.UPlayer;

/**
 * Player chat event.
 * Fired when a player sends a chat message.
 */
@Getter
public final class PlayerChatEvent implements GameEvent {

    private final UPlayer player;
    private final String message;
    private final String serverName;

    public PlayerChatEvent(UPlayer player, String message, String serverName) {
        this.player = player;
        this.message = message;
        this.serverName = serverName;
    }

}

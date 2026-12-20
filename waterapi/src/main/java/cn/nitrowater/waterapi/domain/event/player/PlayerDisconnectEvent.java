package cn.nitrowater.waterapi.domain.event.player;

import lombok.Getter;
import cn.nitrowater.waterapi.domain.event.GameEvent;
import cn.nitrowater.waterapi.domain.model.UPlayer;

import java.util.Optional;

/**
 * Player disconnect event.
 * Fired when a player disconnects from the proxy.
 */

public final class PlayerDisconnectEvent implements GameEvent {

    @Getter
    private final UPlayer player;
    private final String serverName;

    public PlayerDisconnectEvent(UPlayer player, String serverName) {
        this.player = player;
        this.serverName = serverName;
    }

    public Optional<String> getServerName() {
        return Optional.ofNullable(serverName);
    }
}

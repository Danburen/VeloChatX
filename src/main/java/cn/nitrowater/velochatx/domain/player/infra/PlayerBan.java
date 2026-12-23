package cn.nitrowater.velochatx.domain.player.infra;

import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

/**
 * Entity mapped to the {@code player_ban} table.
 *
 * @author Danburen
 * @since 3.0.0
 */
@Getter
@Builder
public class PlayerBan {

    /**
     * Player UUID (PRIMARY KEY, FK -> player.uuid)
     */
    private final String uuid;

    /**
     * Ban expiration time, or {@code null} for a permanent ban.
     */
    private final Instant expiresAt;
}

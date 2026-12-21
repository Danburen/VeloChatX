package cn.nitrowater.velochatx.domain.player.infra;

import lombok.Builder;
import lombok.Getter;

/**
 * Entity mapped to the {@code player_ban} table.
 *
 * @author Danburen
 * @since 2.1.1
 */
@Getter
@Builder
public class PlayerBan {

    /**
     * Player UUID (PRIMARY KEY, FK -> player.uuid)
     */
    private final String uuid;

    /**
     * Ban expiration time in epoch milliseconds, or {@code null} for a permanent ban.
     */
    private final Long expiresAt;
}

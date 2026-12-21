package cn.nitrowater.velochatx.domain.player;

import java.util.UUID;

/**
 * Active cross-server chat ban with the player's stored name and current status.
 *
 * @param uuid       the player's UUID
 * @param playerName the player's stored name (or UUID text when the name is unavailable)
 * @param status     ban status (permanent or remaining duration)
 */
public record BanEntry(UUID uuid, String playerName, BanStatus status) {
}

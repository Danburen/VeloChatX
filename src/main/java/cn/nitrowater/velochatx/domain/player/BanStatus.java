package cn.nitrowater.velochatx.domain.player;

import java.time.Duration;

/**
 * Active ban information for a player.
 *
 * @param permanent whether the ban has no expiration
 * @param remaining remaining duration for a timed ban, {@code null} for a permanent ban
 */
public record BanStatus(boolean permanent, Duration remaining) {

    /**
     * Create a permanent ban status.
     */
    public static BanStatus permanentBan() {
        return new BanStatus(true, null);
    }

    /**
     * Create a timed ban status.
     *
     * @param remaining time left until the ban expires
     */
    public static BanStatus timed(Duration remaining) {
        return new BanStatus(false, remaining);
    }
}

package cn.nitrowater.velochatx.domain.broadcast;

import java.util.Locale;
import java.util.Optional;

/**
 * Delivery scope for an immediate announcement.
 */
public enum AnnouncementScope {

    ALL("all"),
    SERVER("server"),
    CHANNEL("channel");

    private final String token;

    AnnouncementScope(String token) {
        this.token = token;
    }

    public String token() {
        return token;
    }

    /**
     * Parse a user/API scope token. {@code proxy} is kept as a compatibility alias for
     * {@link #ALL}.
     */
    public static Optional<AnnouncementScope> fromToken(String token) {
        if (token == null) {
            return Optional.empty();
        }
        return switch (token.toLowerCase(Locale.ROOT)) {
            case "all", "proxy" -> Optional.of(ALL);
            case "server" -> Optional.of(SERVER);
            case "channel" -> Optional.of(CHANNEL);
            default -> Optional.empty();
        };
    }
}

package cn.nitrowater.velochatx.domain.broadcast;

/**
 * Result of delivering an immediate announcement.
 *
 * @param scope       resolved delivery scope
 * @param target      server id or channel name, or {@code null} for {@code all}
 * @param serverCount number of backend servers covered by the delivery
 */
public record AnnouncementResult(AnnouncementScope scope, String target, int serverCount) {
}

package cn.nitrowater.velochatx.domain.broadcast;

/**
 * Unified request for immediate announcements (command and remote RPC).
 *
 * @param message announcement text without the configured prefix
 * @param scope   delivery scope; defaults to {@link AnnouncementScope#ALL}
 * @param target  server id or channel name for scoped delivery, ignored for {@code all}
 */
public record AnnouncementRequest(String message, AnnouncementScope scope, String target) {

    public AnnouncementRequest {
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("announcement message must not be blank");
        }
        scope = scope == null ? AnnouncementScope.ALL : scope;
        target = target == null ? null : target.trim();
        if (scope != AnnouncementScope.ALL && (target == null || target.isEmpty())) {
            throw new IllegalArgumentException("target is required for scope " + scope.token());
        }
        if (scope == AnnouncementScope.ALL) {
            target = null;
        }
    }
}

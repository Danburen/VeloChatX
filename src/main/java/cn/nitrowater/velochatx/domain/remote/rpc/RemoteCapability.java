package cn.nitrowater.velochatx.domain.remote.rpc;

import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Explicit remote RPC capabilities. There is no local permission tier: the capability list
 * tells the owner-facing dashboard which methods exist, and {@code requiresConfirmation} marks
 * state-changing system operations (such as config reload) that should be confirmed there before
 * sending. There is no generic command or reflection entry point.
 */
public enum RemoteCapability {

    STATUS("status", false),
    ONLINE_PLAYERS("onlinePlayers", false),
    QUERY_AUDIT_LOG("queryAuditLog", false),
    BROADCAST("broadcast", false),
    RELOAD("reload", true);

    private final String method;
    private final boolean requiresConfirmation;

    RemoteCapability(String method, boolean requiresConfirmation) {
        this.method = method;
        this.requiresConfirmation = requiresConfirmation;
    }

    public static Optional<RemoteCapability> fromMethod(String method) {
        if (method == null) {
            return Optional.empty();
        }
        for (RemoteCapability capability : values()) {
            if (capability.method.equals(method)) {
                return Optional.of(capability);
            }
        }
        return Optional.empty();
    }

    public static Set<String> methods() {
        return Arrays.stream(values())
                .map(RemoteCapability::method)
                .collect(Collectors.toUnmodifiableSet());
    }

    public String method() {
        return method;
    }

    /**
     * Whether the user should explicitly confirm this operation before it is sent.
     */
    public boolean requiresConfirmation() {
        return requiresConfirmation;
    }
}

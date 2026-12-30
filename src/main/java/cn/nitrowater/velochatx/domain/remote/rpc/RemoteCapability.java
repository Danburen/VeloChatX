package cn.nitrowater.velochatx.domain.remote.rpc;

import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Explicit remote RPC capabilities.
 * <p>
 * Remote acts as the NitroWater platform entry. It exposes the read-only {@code status}
 * snapshot used by the instance card and the explicit {@code announce} action for immediate
 * announcements. Future capabilities are added here rather than through a generic command
 * endpoint.
 * </p>
 */
public enum RemoteCapability {

    STATUS("status"),
    ANNOUNCE("announce");

    private final String method;

    RemoteCapability(String method) {
        this.method = method;
    }

    public String method() {
        return method;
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
}

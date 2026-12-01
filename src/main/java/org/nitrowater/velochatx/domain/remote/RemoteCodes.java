package org.nitrowater.velochatx.domain.remote;

/** Machine-readable error codes returned by N's instance API. */
public final class RemoteCodes {
    public static final String BAD_PROTOCOL = "instance_bad_protocol";
    public static final String UNAUTHORIZED = "instance_unauthorized";
    public static final String FORBIDDEN = "instance_forbidden";
    public static final String LIMIT_EXCEEDED = "instance_limit_exceeded";
    public static final String CONFLICT = "instance_conflict";
    public static final String RATE_LIMITED = "instance_rate_limited";
    public static final String OFFLINE = "instance_offline";
    /** NitroWater switched the whole instance integration off (503). */
    public static final String DISABLED = "instance_integration_disabled";
    public static final String NOT_FOUND = "not_found";
    public static final String SUCCESS = "success";

    private RemoteCodes() {
    }
}

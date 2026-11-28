package org.nitrowater.velochatx.domain.remote;

import org.nitrowater.waterapi.domain.shared.config.ConfigKey;

/**
 * Configuration keys for the NitroWater remote monitoring integration.
 *
 * <p>There is deliberately no {@code remote.instance-id}: the instance UUID is
 * generated and persisted by the plugin itself in H2.</p>
 *
 * @since 2.1.0
 * @author Danburen
 */
public enum RemoteConfigKey implements ConfigKey {
    /** Whether the remote client should start automatically on proxy startup. */
    ENABLED("remote.enable", false),
    /** Site root of N, e.g. {@code https://n.example.com}; the plugin appends the versioned API prefix. */
    ENDPOINT("remote.endpoint", ""),
    /** Fallback heartbeat interval when N does not provide one. */
    HEARTBEAT_INTERVAL("remote.heartbeat-interval", 30_000L),
    /** Fallback status interval when N does not provide one. */
    REPORT_INTERVAL("remote.report-interval", 5_000L),
    /** Comment ping interval advertised by N's SSE stream (used as a read watchdog hint). */
    SSE_PING("remote.sse-ping", 20_000L),
    /** Maximum UTF-8 size of the {@code data} object sent to {@code /status}. */
    PAYLOAD_LIMIT("remote.payload-limit", 2_048),
    /** Whether HTTPS certificates are verified; disable only for local debugging. */
    TLS_VERIFY("remote.tls.verify", true),
    /** Maximum number of outbox rows kept locally. */
    QUEUE_LIMIT("remote.queue-limit", 200);

    private final String key;
    private final Object defaultValue;

    RemoteConfigKey(String key, Object defaultValue) {
        this.key = key;
        this.defaultValue = defaultValue;
    }

    @Override
    public String getKey() {
        return key;
    }

    @Override
    public Object getDefaultValue() {
        return defaultValue;
    }
}

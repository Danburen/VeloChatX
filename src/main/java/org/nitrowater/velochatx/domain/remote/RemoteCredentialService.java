package org.nitrowater.velochatx.domain.remote;

import org.nitrowater.waterapi.domain.shared.config.Config;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Owns the remote API key and the plugin-generated instance UUID.
 * <p>
 * Identity is {@code (key_id, instanceId)}. Rotating the key with {@code vcx remote set} keeps
 * both the UUID and the cached display name; only a real 409 clone conflict rotates the UUID.
 * The {@code VCX_REMOTE_API_KEY} environment variable wins over the stored key and is never
 * written to disk.
 * </p>
 */
public final class RemoteCredentialService {

    public static final String ENV_KEY = "VCX_REMOTE_API_KEY";
    private static final String PREFIX = "nw_";
    private static final int KEY_BODY_LENGTH = 43;

    private final Config mainConfig;
    private final Supplier<Config> remoteConfig;
    private final RemoteCredentialStore repository;
    private final RemoteSecretCodec codec;

    private volatile RemoteCredential credential;
    private volatile String environmentKey;

    /** Single-config constructor for tests. */
    public RemoteCredentialService(Config config, RemoteCredentialStore repository, RemoteSecretCodec codec) {
        this(config, () -> config, repository, codec);
    }

    /** Production constructor: options from {@code remote.yml}, debug flag from the main config. */
    public RemoteCredentialService(Config mainConfig, RemoteConfigService remoteConfig,
                                   RemoteCredentialStore repository, RemoteSecretCodec codec) {
        this(mainConfig, remoteConfig::getConfig, repository, codec);
    }

    private RemoteCredentialService(Config mainConfig, Supplier<Config> remoteConfig,
                                    RemoteCredentialStore repository, RemoteSecretCodec codec) {
        this.mainConfig = mainConfig;
        this.remoteConfig = remoteConfig;
        this.repository = repository;
        this.codec = codec;
        this.credential = repository.find().orElse(null);
        String env = System.getenv(ENV_KEY);
        this.environmentKey = isValidKey(env) ? env : null;
        // An env-only first run still needs a persistent UUID (409 self-heal writes it back to
        // H2). Store a credential row with EMPTY key fields: the env key itself is never persisted.
        if (this.credential == null && this.environmentKey != null) {
            RemoteCredential fresh = new RemoteCredential(1, "", "", "", new byte[0],
                    newInstanceId(), "", "", "IDLE", System.currentTimeMillis(), null);
            try {
                repository.save(fresh);
            } catch (RuntimeException ignored) {
                // Keep the in-memory identity even when H2 is unavailable.
            }
            this.credential = fresh;
        } else if (this.credential != null && this.credential.instanceId().isEmpty()) {
            rotateInstanceId();
        }
    }

    public boolean enabled() {
        return remoteConfig.get().get(RemoteConfigKey.ENABLED);
    }

    public String endpoint() {
        String value = remoteConfig.get().get(RemoteConfigKey.ENDPOINT);
        return value == null ? "" : value.trim();
    }

    public long heartbeatInterval() {
        return RemoteDefaults.HEARTBEAT_INTERVAL_MS;
    }

    public long reportInterval() {
        return RemoteDefaults.REPORT_INTERVAL_MS;
    }

    public long ssePing() {
        return RemoteDefaults.SSE_PING_MS;
    }

    public int payloadLimit() {
        return RemoteDefaults.PAYLOAD_LIMIT_BYTES;
    }

    /** Always on, except for a debug-only system property / environment override. */
    public boolean tlsVerify() {
        if (mainConfig == null || !Boolean.TRUE.equals(mainConfig.get("debug", false))) {
            return RemoteDefaults.TLS_VERIFY;
        }
        String override = System.getProperty(RemoteDefaults.TLS_VERIFY_PROPERTY);
        if (override == null || override.isBlank()) {
            override = System.getenv(RemoteDefaults.TLS_VERIFY_ENV);
        }
        return !"false".equalsIgnoreCase(override == null ? "" : override.trim());
    }

    public int queueLimit() {
        return RemoteDefaults.QUEUE_LIMIT;
    }

    /** @return the active key (environment first), or {@code null} when none is configured */
    public String apiKey() {
        if (environmentKey != null) {
            return environmentKey;
        }
        RemoteCredential current = credential;
        if (current == null || current.secretEnc().length == 0) {
            return null;
        }
        try {
            return codec.decrypt(current.secretEnc());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Cannot decrypt remote credential", e);
        }
    }

    public boolean hasKey() {
        return apiKey() != null;
    }

    /** @return a log-safe form, e.g. {@code nw_****ab12} */
    public String maskedKey() {
        String key = apiKey();
        return key == null ? "<none>" : mask(key);
    }

    public Optional<String> instanceId() {
        RemoteCredential current = credential;
        return current == null || current.instanceId().isEmpty()
                ? Optional.empty() : Optional.of(current.instanceId());
    }

    public String displayName() {
        RemoteCredential current = credential;
        return current == null ? "" : current.displayName();
    }

    public String status() {
        RemoteCredential current = credential;
        return current == null ? "DISCONNECTED" : current.status();
    }

    public void markStatus(String status) {
        RemoteCredential current = credential;
        if (current == null || status == null || status.equals(current.status())) {
            return;
        }
        RemoteCredential updated = new RemoteCredential(current.id(), current.keyId(), current.keyLast4(),
                current.keyHash(), current.secretEnc(), current.instanceId(), current.displayName(),
                current.scopes(), status, current.createdAt(), current.rotatedAt());
        credential = updated;
        try {
            repository.updateStatus(updated.id(), status);
        } catch (RuntimeException ignored) {
            // Status is diagnostic only; never break the connection loop over a failed write.
        }
    }

    /** Cache the display name echoed by N on heartbeat so page renames stay in sync. */
    public void updateDisplayName(String name) {
        RemoteCredential current = credential;
        if (current == null || name == null || name.isEmpty() || name.equals(current.displayName())) {
            return;
        }
        RemoteCredential updated = new RemoteCredential(current.id(), current.keyId(), current.keyLast4(),
                current.keyHash(), current.secretEnc(), current.instanceId(), name,
                current.scopes(), current.status(), current.createdAt(), current.rotatedAt());
        credential = updated;
        try {
            repository.updateDisplayName(updated.id(), name);
        } catch (RuntimeException ignored) {
            // Best effort; the in-memory cache still tracks the new name.
        }
    }

    /**
     * Install or rotate the API key. The instance UUID and display name are deliberately kept.
     *
     * @throws IllegalArgumentException when the key does not match {@code nw_<43 base64url>}
     */
    public void setKey(String rawKey) {
        if (!isValidKey(rawKey)) {
            throw new IllegalArgumentException("Invalid api key: expected nw_ + 43 base64url characters");
        }
        RemoteCredential current = credential;
        long now = System.currentTimeMillis();
        String instance = current != null && !current.instanceId().isEmpty()
                ? current.instanceId() : newInstanceId();
        String display = current == null ? "" : current.displayName();
        String scopes = current == null ? "" : current.scopes();
        byte[] encrypted;
        try {
            encrypted = codec.encrypt(rawKey);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Cannot encrypt remote credential", e);
        }
        RemoteCredential updated = new RemoteCredential(
                current == null ? 1 : current.id(),
                keyId(rawKey), last4(rawKey), hash(rawKey), encrypted, instance, display,
                scopes, "IDLE", current == null ? now : current.createdAt(), now);
        repository.save(updated);
        credential = updated;
        // An explicit set does not override the environment override; both point at the same key
        // semantics, but env is intentionally non-persistent and evaluated on every startup.
    }

    /**
     * Rotate the instance UUID after a clone conflict (409). Never touches key or display name.
     *
     * @return {@code false} when H2 refused the write, in which case the old UUID stays in use
     */
    public boolean rotateInstanceId() {
        RemoteCredential current = credential;
        if (current == null) {
            return false;
        }
        String fresh = newInstanceId();
        long now = System.currentTimeMillis();
        try {
            if (!repository.updateInstanceId(current.id(), fresh, now)) {
                return false;
            }
        } catch (RuntimeException e) {
            return false;
        }
        credential = new RemoteCredential(current.id(), current.keyId(), current.keyLast4(),
                current.keyHash(), current.secretEnc(), fresh, current.displayName(),
                current.scopes(), current.status(), current.createdAt(), now);
        return true;
    }

    // ---------- key format / masking ----------

    public static boolean isValidKey(String key) {
        if (key == null || !key.startsWith(PREFIX) || key.length() != PREFIX.length() + KEY_BODY_LENGTH) {
            return false;
        }
        for (int i = PREFIX.length(); i < key.length(); i++) {
            char c = key.charAt(i);
            boolean allowed = (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z')
                    || (c >= '0' && c <= '9') || c == '-' || c == '_';
            if (!allowed) {
                return false;
            }
        }
        return true;
    }

    public static String mask(String key) {
        if (key == null) {
            return "<none>";
        }
        return PREFIX + "****" + last4(key);
    }

    private static String last4(String key) {
        return key.substring(Math.max(0, key.length() - 4));
    }

    private static String hash(String key) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    /** Local stand-in for N's key id, derived from the key hash (N remains authoritative). */
    private static String keyId(String key) {
        String digest = hash(key);
        return "local-" + digest.substring(0, 16);
    }

    private static String newInstanceId() {
        return UUID.randomUUID().toString();
    }
}

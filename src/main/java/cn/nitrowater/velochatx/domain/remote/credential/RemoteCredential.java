package cn.nitrowater.velochatx.domain.remote.credential;

import java.time.Instant;

/**
 * Singleton row in {@code remote_credential}. The secret is always stored encrypted.
 */
public record RemoteCredential(int id, String keyId, String keyLast4, String keyHash, byte[] secretEnc,
                               String instanceId, String displayName, String scopes,
                               RemoteConnectionStatus status, Instant createdAt, Instant rotatedAt) {
    public RemoteCredential {
        keyId = keyId == null ? "" : keyId;
        keyLast4 = keyLast4 == null ? "" : keyLast4;
        keyHash = keyHash == null ? "" : keyHash;
        secretEnc = secretEnc == null ? new byte[0] : secretEnc;
        instanceId = instanceId == null ? "" : instanceId;
        scopes = scopes == null ? "" : scopes;
        status = status == null ? RemoteConnectionStatus.IDLE : status;
    }

    public RemoteCredential withStatus(RemoteConnectionStatus newStatus) {
        return new RemoteCredential(id, keyId, keyLast4, keyHash, secretEnc, instanceId, displayName,
                scopes, newStatus, createdAt, rotatedAt);
    }

    public RemoteCredential withDisplayName(String newDisplayName) {
        return new RemoteCredential(id, keyId, keyLast4, keyHash, secretEnc, instanceId, newDisplayName,
                scopes, status, createdAt, rotatedAt);
    }

    public RemoteCredential withInstanceId(String newInstanceId, Instant newRotatedAt) {
        return new RemoteCredential(id, keyId, keyLast4, keyHash, secretEnc, newInstanceId, displayName,
                scopes, status, createdAt, newRotatedAt);
    }
}

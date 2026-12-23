package cn.nitrowater.velochatx.domain.remote.credential;

import java.time.Instant;
import java.util.Optional;

/**
 * Persistence contract for the singleton remote credential row.
 */
public interface RemoteCredentialStore {

    Optional<RemoteCredential> find();

    void save(RemoteCredential credential);

    boolean updateInstanceId(int id, String instanceId, Instant rotatedAt);

    boolean updateDisplayName(int id, String displayName);

    void updateStatus(int id, RemoteConnectionStatus status);
}

package org.nitrowater.velochatx.domain.remote;

import java.util.Optional;

/** Persistence contract for the singleton remote credential row. */
public interface RemoteCredentialStore {

    Optional<RemoteCredential> find();

    void save(RemoteCredential credential);

    boolean updateInstanceId(int id, String instanceId, Long rotatedAt);

    boolean updateDisplayName(int id, String displayName);

    void updateStatus(int id, String status);
}

package cn.nitrowater.velochatx.domain.remote.credential;

import cn.nitrowater.waterapi.domain.infra.io.database.BaseMapper;
import cn.nitrowater.waterapi.domain.infra.io.database.Database;
import cn.nitrowater.waterapi.domain.infra.io.database.JdbcTime;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;

/**
 * Persistence for the singleton remote credential row (id = 1).
 */
public final class RemoteCredentialRepository extends BaseMapper<RemoteCredential, Integer>
        implements RemoteCredentialStore {

    private static final String COLUMNS =
            "id, key_id, key_last4, key_hash, secret_enc, instance_id, display_name, "
                    + "scopes, status, created_at, rotated_at";

    public RemoteCredentialRepository(Database database) {
        super(database);
    }

    private static Object[] values(RemoteCredential credential) {
        return new Object[]{credential.id(), credential.keyId(), credential.keyLast4(),
                credential.keyHash(), credential.secretEnc(), credential.instanceId(),
                credential.displayName(), credential.scopes(), credential.status().code(),
                credential.createdAt(), credential.rotatedAt()};
    }

    /**
     * {@link #values(RemoteCredential)} without the leading id, plus the WHERE id parameter.
     */
    private static Object[] updateValues(RemoteCredential credential) {
        return new Object[]{credential.keyId(), credential.keyLast4(), credential.keyHash(),
                credential.secretEnc(), credential.instanceId(), credential.displayName(),
                credential.scopes(), credential.status().code(), credential.createdAt(),
                credential.rotatedAt(), credential.id()};
    }

    private static RemoteCredential map(ResultSet rs) throws SQLException {
        return new RemoteCredential(
                rs.getInt("id"),
                rs.getString("key_id"),
                rs.getString("key_last4"),
                rs.getString("key_hash"),
                rs.getBytes("secret_enc"),
                rs.getString("instance_id"),
                rs.getString("display_name"),
                rs.getString("scopes"),
                RemoteConnectionStatus.fromCode(rs.getInt("status")),
                JdbcTime.getInstant(rs, "created_at"),
                JdbcTime.getInstant(rs, "rotated_at")
        );
    }

    public Optional<RemoteCredential> find() {
        return findById(1);
    }

    @Override
    public Optional<RemoteCredential> findById(Integer id) {
        return executeQuery("SELECT " + COLUMNS + " FROM remote_credential WHERE id = ?",
                new Object[]{id}, rs -> rs.next() ? Optional.of(map(rs)) : Optional.empty());
    }

    @Override
    public int insert(RemoteCredential entity) {
        executeUpdate("INSERT INTO remote_credential (" + COLUMNS + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                values(entity));
        return 1;
    }

    @Override
    public int update(RemoteCredential entity) {
        return executeUpdateWithCount(
                "UPDATE remote_credential SET key_id = ?, key_last4 = ?, key_hash = ?, "
                        + "secret_enc = ?, instance_id = ?, display_name = ?, scopes = ?, status = ?, "
                        + "created_at = ?, rotated_at = ? WHERE id = ?",
                updateValues(entity));
    }

    @Override
    public int delete(Integer id) {
        return executeUpdateWithCount("DELETE FROM remote_credential WHERE id = ?", new Object[]{id});
    }

    /**
     * Insert or replace the singleton row.
     */
    public void save(RemoteCredential credential) {
        if (update(credential) == 0) {
            insert(credential);
        }
    }

    /**
     * @return {@code true} when the new UUID was written; {@code false} keeps the cached old one
     */
    public boolean updateInstanceId(int id, String instanceId, Instant rotatedAt) {
        return executeUpdateWithCount(
                "UPDATE remote_credential SET instance_id = ?, rotated_at = ? WHERE id = ?",
                new Object[]{instanceId, rotatedAt, id}) > 0;
    }

    public boolean updateDisplayName(int id, String displayName) {
        return executeUpdateWithCount(
                "UPDATE remote_credential SET display_name = ? WHERE id = ?",
                new Object[]{displayName, id}) > 0;
    }

    public void updateStatus(int id, RemoteConnectionStatus status) {
        executeUpdate("UPDATE remote_credential SET status = ? WHERE id = ?",
                new Object[]{status.code(), id});
    }
}

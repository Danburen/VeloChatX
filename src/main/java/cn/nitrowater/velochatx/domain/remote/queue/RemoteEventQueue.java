package cn.nitrowater.velochatx.domain.remote.queue;

import cn.nitrowater.velochatx.domain.remote.RemoteDto;
import cn.nitrowater.velochatx.domain.remote.RemoteJson;
import cn.nitrowater.waterapi.domain.infra.io.database.BaseMapper;
import cn.nitrowater.waterapi.domain.infra.io.database.Database;
import com.google.gson.JsonObject;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Durable outbox for command results. Rows are written before any network attempt so a plugin
 * restart cannot lose a result, and removed only after N acknowledges it.
 */
public final class RemoteEventQueue extends BaseMapper<RemoteEventQueue.StoredResult, Long>
        implements RemoteResultOutbox {

    private static final int DRAIN_BATCH = 50;

    /**
     * Persisted row shape: the wire body plus the command id kept outside the body.
     */
    public record StoredResult(String commandId, String status, String message, JsonObject data) {
    }

    public RemoteEventQueue(Database database) {
        super(database);
    }

    private static StoredResult parseStored(String payload) {
        JsonObject json = RemoteJson.parseObject(payload);
        return new StoredResult(
                RemoteJson.string(json, "commandId", ""),
                RemoteJson.string(json, "status", "ERROR"),
                json.has("message") && !json.get("message").isJsonNull()
                        ? RemoteJson.string(json, "message", null) : null,
                json.has("data") && json.get("data").isJsonObject()
                        ? json.getAsJsonObject("data") : RemoteJson.object());
    }

    @Override
    public void enqueue(String commandId, RemoteDto.CommandResultReq result) {
        insert(new StoredResult(commandId, result.status(), result.message(), result.data()));
    }

    @Override
    public Optional<StoredResult> findById(Long id) {
        return executeQuery("SELECT id, payload FROM remote_event_queue WHERE id = ?", new Object[]{id},
                rs -> rs.next() ? Optional.of(parseStored(rs.getString("payload"))) : Optional.empty());
    }

    @Override
    public int insert(StoredResult entity) {
        executeUpdate("INSERT INTO remote_event_queue (payload, created_at) VALUES (?, ?)",
                new Object[]{RemoteJson.write(entity), Instant.now()});
        return 1;
    }

    @Override
    public int update(StoredResult entity) {
        return 0; // outbox rows are immutable; delete + insert instead
    }

    @Override
    public int delete(Long id) {
        return executeUpdateWithCount("DELETE FROM remote_event_queue WHERE id = ?", new Object[]{id});
    }

    /**
     * @return the oldest batch (caller deletes acknowledged ids)
     */
    @Override
    public List<QueuedResult> drain() {
        return executeQuery("SELECT id, payload FROM remote_event_queue ORDER BY id ASC LIMIT " + DRAIN_BATCH,
                new Object[0], rs -> {
                    List<QueuedResult> results = new ArrayList<>();
                    while (rs.next()) {
                        StoredResult stored = parseStored(rs.getString("payload"));
                        results.add(new QueuedResult(rs.getLong("id"), stored.commandId(),
                                new RemoteDto.CommandResultReq(
                                        stored.status(), stored.message(), stored.data())));
                    }
                    return results;
                });
    }

    public void delete(long id) {
        delete(Long.valueOf(id));
    }

    @Override
    public int count() {
        return executeQuery("SELECT COUNT(*) FROM remote_event_queue", new Object[0],
                rs -> rs.next() ? rs.getInt(1) : 0);
    }

    /**
     * Keep the outbox bounded; oldest rows are dropped first.
     */
    @Override
    public void trim(int limit) {
        List<Long> ids = executeQuery("SELECT id FROM remote_event_queue ORDER BY id ASC", new Object[0],
                rs -> {
                    List<Long> found = new ArrayList<>();
                    while (rs.next()) {
                        found.add(rs.getLong(1));
                    }
                    return found;
                });
        int excess = ids.size() - Math.max(0, limit);
        for (int i = 0; i < excess; i++) {
            delete(ids.get(i));
        }
    }
}

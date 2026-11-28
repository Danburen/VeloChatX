package org.nitrowater.velochatx.domain.remote;

import com.google.gson.JsonObject;
import org.nitrowater.waterapi.domain.infra.io.database.BaseMapper;
import org.nitrowater.waterapi.domain.infra.io.database.Database;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Durable outbox for command results. Rows are written before any network attempt so a plugin
 * restart cannot lose a result, and removed only after N acknowledges it.
 */
public final class RemoteEventQueue extends BaseMapper<RemoteDto.CommandResultReq, Long>
        implements RemoteResultOutbox {

    private static final int DRAIN_BATCH = 50;

    public RemoteEventQueue(Database database) {
        super(database);
    }

    @Override
    public void enqueue(RemoteDto.CommandResultReq result) {
        executeUpdate("INSERT INTO remote_event_queue (payload, created_at) VALUES (?, ?)",
                new Object[]{RemoteJson.write(result), System.currentTimeMillis()});
    }

    @Override
    public Optional<RemoteDto.CommandResultReq> findById(Long id) {
        return executeQuery("SELECT id, payload FROM remote_event_queue WHERE id = ?", new Object[]{id},
                rs -> rs.next()
                        ? Optional.of(parse(rs.getLong("id"), rs.getString("payload")).result())
                        : Optional.empty());
    }

    @Override
    public int insert(RemoteDto.CommandResultReq entity) {
        executeUpdate("INSERT INTO remote_event_queue (payload, created_at) VALUES (?, ?)",
                new Object[]{RemoteJson.write(entity), System.currentTimeMillis()});
        return 1;
    }

    @Override
    public int update(RemoteDto.CommandResultReq entity) {
        return 0; // outbox rows are immutable; delete + insert instead
    }

    @Override
    public int delete(Long id) {
        return executeUpdateWithCount("DELETE FROM remote_event_queue WHERE id = ?", new Object[]{id});
    }

    /** @return the oldest batch (caller deletes acknowledged ids) */
    @Override
    public List<QueuedResult> drain() {
        return executeQuery("SELECT id, payload FROM remote_event_queue ORDER BY id ASC LIMIT " + DRAIN_BATCH,
                new Object[0], rs -> {
                    List<QueuedResult> results = new ArrayList<>();
                    while (rs.next()) {
                        results.add(parse(rs.getLong("id"), rs.getString("payload")));
                    }
                    return results;
                });
    }

    public void delete(long id) {
        executeUpdate("DELETE FROM remote_event_queue WHERE id = ?", new Object[]{id});
    }

    @Override
    public int count() {
        return executeQuery("SELECT COUNT(*) FROM remote_event_queue", new Object[0],
                rs -> rs.next() ? rs.getInt(1) : 0);
    }

    /** Keep the outbox bounded; oldest rows are dropped first. */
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

    private static QueuedResult parse(long id, String payload) {
        JsonObject json = RemoteJson.parseObject(payload);
        return new QueuedResult(id, new RemoteDto.CommandResultReq(
                RemoteJson.string(json, "commandId", ""),
                RemoteJson.string(json, "result", "ERROR"),
                json.has("data") && json.get("data").isJsonObject()
                        ? json.getAsJsonObject("data") : RemoteJson.object(),
                json.has("error") && !json.get("error").isJsonNull()
                        ? RemoteJson.string(json, "error", null) : null));
    }
}

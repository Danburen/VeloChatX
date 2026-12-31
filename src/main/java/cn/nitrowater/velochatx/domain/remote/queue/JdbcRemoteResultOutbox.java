package cn.nitrowater.velochatx.domain.remote.queue;

import cn.nitrowater.velochatx.domain.remote.protocol.RemoteDto;
import cn.nitrowater.waterapi.domain.infra.io.database.BaseMapper;
import cn.nitrowater.waterapi.domain.infra.io.database.Database;
import cn.nitrowater.waterapi.utils.JsonUtil;
import com.google.gson.JsonObject;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Durable outbox for command results. Rows are written before any network attempt so a plugin
 * restart cannot lose a result, and removed only after N acknowledges it.
 */
public final class JdbcRemoteResultOutbox extends BaseMapper<RemoteResultOutbox.QueuedResult, Long>
        implements RemoteResultOutbox {

    private static final int DRAIN_BATCH = 50;

    public JdbcRemoteResultOutbox(Database database) {
        super(database);
    }

    private static QueuedResult parseRow(ResultSet rs) throws SQLException {
        JsonObject json = JsonUtil.parseObject(rs.getString("payload"));
        String message = json.has("message") && !json.get("message").isJsonNull()
                ? JsonUtil.string(json, "message", null) : null;
        JsonObject data = json.has("data") && json.get("data").isJsonObject()
                ? json.getAsJsonObject("data") : JsonUtil.object();
        return new QueuedResult(
                rs.getLong("id"),
                JsonUtil.string(json, "commandId", ""),
                new RemoteDto.CommandResultReq(
                        JsonUtil.string(json, "status", "ERROR"), message, data));
    }

    @Override
    public void enqueue(String commandId, RemoteDto.CommandResultReq result) {
        insert(new QueuedResult(0L, commandId, result));
    }

    @Override
    public Optional<QueuedResult> findById(Long id) {
        return executeQuery("SELECT id, payload FROM remote_event_queue WHERE id = ?", new Object[]{id},
                rs -> rs.next() ? Optional.of(parseRow(rs)) : Optional.empty());
    }

    @Override
    public int insert(QueuedResult entity) {
        JsonObject json = JsonUtil.object();
        json.addProperty("commandId", entity.commandId());
        json.addProperty("status", entity.result().status());
        json.addProperty("message", entity.result().message());
        json.add("data", entity.result().data() == null ? JsonUtil.object() : entity.result().data());
        executeUpdate("INSERT INTO remote_event_queue (payload, created_at) VALUES (?, ?)",
                new Object[]{JsonUtil.write(json), Instant.now()});
        return 1;
    }

    @Override
    public int update(QueuedResult entity) {
        return 0; // outbox rows are immutable; delete + insert instead
    }

    @Override
    public int delete(Long id) {
        return executeUpdateWithCount("DELETE FROM remote_event_queue WHERE id = ?", new Object[]{id});
    }

    @Override
    public void delete(long id) {
        delete(Long.valueOf(id));
    }

    @Override
    public List<QueuedResult> drain() {
        return executeQuery("SELECT id, payload FROM remote_event_queue ORDER BY id ASC LIMIT " + DRAIN_BATCH,
                new Object[0], rs -> {
                    List<QueuedResult> results = new ArrayList<>();
                    while (rs.next()) {
                        results.add(parseRow(rs));
                    }
                    return results;
                });
    }

    @Override
    public int count() {
        return executeQuery("SELECT COUNT(*) FROM remote_event_queue", new Object[0],
                rs -> rs.next() ? rs.getInt(1) : 0);
    }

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

package cn.nitrowater.velochatx.domain.remote.audit;

import cn.nitrowater.waterapi.domain.infra.io.database.BaseMapper;
import cn.nitrowater.waterapi.domain.infra.io.database.Database;
import cn.nitrowater.waterapi.domain.infra.io.database.PageRequest;
import cn.nitrowater.waterapi.domain.infra.io.database.PageResult;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import cn.nitrowater.velochatx.domain.remote.RemoteJson;
import cn.nitrowater.velochatx.domain.shared.Initializable;

/**
 * Persistent audit trail of remote command executions, backed by H2.
 * <p>
 * The database keeps the latest {@value #STORED_LIMIT} entries; the status payload and cached
 * accessors expose the latest {@value #RECENT_LIMIT}. Entries are traceable back to N by command
 * id without storing message parameters or credentials.
 * </p>
 */
public final class RemoteAuditLog extends BaseMapper<RemoteAuditLog.Entry, Long>
        implements Initializable {

    private static final int RECENT_LIMIT = 5;
    private static final int STORED_LIMIT = 200;
    private static final int MAX_ERROR_LENGTH = 192;
    private static final String COLUMNS =
            "id, command_id, method, result, error, finished_at";

    public record Entry(String commandId, String method, String result, String error, long finishedAt) {
    }

    private final Deque<Entry> recent = new ArrayDeque<>();

    public RemoteAuditLog(Database database) {
        super(database);
    }

    /** Load the most recent audit rows from H2 into the in-memory cache. */
    @Override
    public void init() {
        loadRecent();
    }

    public synchronized void record(Entry entry) {
        if (entry == null) {
            return;
        }
        String error = entry.error() == null ? "" : entry.error();
        if (error.length() > MAX_ERROR_LENGTH) {
            error = error.substring(0, MAX_ERROR_LENGTH);
        }
        Entry clean = new Entry(
                entry.commandId() == null ? "" : entry.commandId(),
                entry.method() == null ? "" : entry.method(),
                entry.result() == null ? "" : entry.result(),
                error,
                entry.finishedAt());
        insert(clean);
        trimStored();
        recent.addLast(clean);
        while (recent.size() > RECENT_LIMIT) {
            recent.removeFirst();
        }
    }

    public synchronized Optional<Entry> last() {
        return Optional.ofNullable(recent.peekLast());
    }

    public synchronized List<Entry> recent() {
        return List.copyOf(recent);
    }

    /** Paginate the persisted audit rows, newest first. */
    public PageResult<Entry> page(PageRequest request) {
        return executePage(
                "SELECT COUNT(*) FROM remote_audit_log", new Object[0],
                "SELECT " + COLUMNS + " FROM remote_audit_log ORDER BY id DESC", new Object[0],
                request, rs -> {
                    List<Entry> found = new ArrayList<>();
                    while (rs.next()) {
                        found.add(map(rs));
                    }
                    return found;
                });
    }

    /** Add {@code lastCommandResult} and {@code recentCommandResults} to a status payload. */
    public synchronized void appendTo(JsonObject data) {
        if (data == null || recent.isEmpty()) {
            return;
        }
        last().ifPresent(entry -> data.add("lastCommandResult", toJson(entry)));
        JsonArray list = new JsonArray();
        for (Entry entry : recent) {
            list.add(toJson(entry));
        }
        data.add("recentCommandResults", list);
    }

    @Override
    public Optional<Entry> findById(Long id) {
        return executeQuery("SELECT " + COLUMNS + " FROM remote_audit_log WHERE id = ?",
                new Object[]{id}, rs -> rs.next() ? Optional.of(map(rs)) : Optional.empty());
    }

    @Override
    public int insert(Entry entry) {
        executeUpdate("INSERT INTO remote_audit_log "
                        + "(command_id, method, result, error, finished_at) VALUES (?, ?, ?, ?, ?)",
                new Object[]{entry.commandId(), entry.method(), entry.result(),
                        entry.error().isEmpty() ? null : entry.error(), entry.finishedAt()});
        return 1;
    }

    @Override
    public int update(Entry entry) {
        return 0; // audit rows are immutable
    }

    @Override
    public int delete(Long id) {
        return executeUpdateWithCount("DELETE FROM remote_audit_log WHERE id = ?", new Object[]{id});
    }

    private void loadRecent() {
        List<Entry> newestFirst = executeQuery(
                "SELECT " + COLUMNS + " FROM remote_audit_log ORDER BY id DESC LIMIT " + RECENT_LIMIT,
                new Object[0], rs -> {
                    List<Entry> found = new ArrayList<>();
                    while (rs.next()) {
                        found.add(map(rs));
                    }
                    return found;
                });
        recent.clear();
        for (Entry entry : newestFirst) {
            recent.addFirst(entry);
        }
    }

    private void trimStored() {
        List<Long> ids = executeQuery("SELECT id FROM remote_audit_log ORDER BY id ASC",
                new Object[0], rs -> {
                    List<Long> found = new ArrayList<>();
                    while (rs.next()) {
                        found.add(rs.getLong(1));
                    }
                    return found;
                });
        int excess = ids.size() - STORED_LIMIT;
        for (int i = 0; i < excess; i++) {
            delete(ids.get(i));
        }
    }

    private static Entry map(ResultSet rs) throws SQLException {
        String error = rs.getString("error");
        return new Entry(
                rs.getString("command_id"),
                rs.getString("method"),
                rs.getString("result"),
                error == null ? "" : error,
                rs.getLong("finished_at"));
    }

    public static JsonObject toJson(Entry entry) {
        JsonObject json = RemoteJson.object();
        json.addProperty("id", entry.commandId());
        json.addProperty("method", entry.method());
        json.addProperty("result", entry.result());
        if (!entry.error().isEmpty()) {
            json.addProperty("error", entry.error());
        }
        json.addProperty("finishedAt", entry.finishedAt());
        return json;
    }
}

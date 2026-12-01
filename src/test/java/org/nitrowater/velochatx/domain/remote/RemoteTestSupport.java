package org.nitrowater.velochatx.domain.remote;

import com.google.gson.JsonObject;
import org.nitrowater.waterapi.common.AnsiColor;
import org.nitrowater.waterapi.domain.logger.LoggerService;
import org.nitrowater.waterapi.domain.shared.config.Config;
import org.nitrowater.waterapi.domain.shared.config.FileConfigData;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Logger;

/** Shared in-memory fakes for the remote unit tests. */
final class RemoteTestSupport {

    static final String KEY_ONE = "nw_" + "A".repeat(43);
    static final String KEY_TWO = "nw_" + "B".repeat(43);

    private RemoteTestSupport() {
    }

    static final class FakeStore implements RemoteCredentialStore {
        RemoteCredential row;
        boolean failInstanceUpdate;

        @Override
        public Optional<RemoteCredential> find() {
            return Optional.ofNullable(row);
        }

        @Override
        public void save(RemoteCredential credential) {
            row = credential;
        }

        @Override
        public boolean updateInstanceId(int id, String instanceId, Long rotatedAt) {
            if (failInstanceUpdate || row == null) {
                return false;
            }
            row = new RemoteCredential(row.id(), row.keyId(), row.keyLast4(), row.keyHash(),
                    row.secretEnc(), instanceId, row.displayName(), row.scopes(), row.status(),
                    row.createdAt(), rotatedAt);
            return true;
        }

        @Override
        public boolean updateDisplayName(int id, String displayName) {
            if (row == null) {
                return false;
            }
            row = new RemoteCredential(row.id(), row.keyId(), row.keyLast4(), row.keyHash(),
                    row.secretEnc(), row.instanceId(), displayName, row.scopes(), row.status(),
                    row.createdAt(), row.rotatedAt());
            return true;
        }

        @Override
        public void updateStatus(int id, String status) {
            if (row == null) {
                return;
            }
            row = new RemoteCredential(row.id(), row.keyId(), row.keyLast4(), row.keyHash(),
                    row.secretEnc(), row.instanceId(), row.displayName(), row.scopes(), status,
                    row.createdAt(), row.rotatedAt());
        }
    }

    static final class FakeOutbox implements RemoteResultOutbox {
        final List<RemoteDto.CommandResultReq> rows = new ArrayList<>();

        @Override
        public void enqueue(RemoteDto.CommandResultReq result) {
            rows.add(result);
        }

        @Override
        public List<QueuedResult> drain() {
            List<QueuedResult> out = new ArrayList<>();
            for (int i = 0; i < rows.size(); i++) {
                out.add(new QueuedResult(i, rows.get(i)));
            }
            return out;
        }

        @Override
        public void delete(long id) {
            if (id >= 0 && id < rows.size()) {
                rows.remove((int) id);
            }
        }

        @Override
        public int count() {
            return rows.size();
        }

        @Override
        public void trim(int limit) {
            while (rows.size() > limit) {
                rows.remove(0);
            }
        }
    }

    static final class FakeLogger implements LoggerService {
        final List<String> warnings = new ArrayList<>();
        final List<String> infos = new ArrayList<>();
        final List<String> debugs = new ArrayList<>();

        @Override
        public Logger getLogger() {
            return Logger.getLogger("remote-test");
        }

        @Override
        public void info(String message) {
            infos.add(message);
        }

        @Override
        public void warning(String message) {
            warnings.add(message);
        }

        @Override
        public void error(String message) {
        }

        @Override
        public void logMessage(String message) {
        }

        @Override
        public void autoLogMessageWithColor(String message, AnsiColor color) {
        }

        @Override
        public void warning(String template, Object... args) {
            warnings.add(template);
        }

        @Override
        public void debug(String template, Object... args) {
            debugs.add(MessageFormat.format(template, args));
        }

        @Override
        public void info(String template, Object... args) {
        }

        @Override
        public void debug(String message) {
            debugs.add(message);
        }

        @Override
        public void setDebugMode(Boolean debug) {
        }

        @Override
        public void setMessageColorParseMode(Boolean messageColorParseMode) {
        }
    }

    /** Runs submitted work inline so result handling is deterministic in tests. */
    static final class DirectExecutor extends AbstractExecutorService {
        @Override
        public void execute(Runnable command) {
            command.run();
        }

        @Override
        public void shutdown() {
        }

        @Override
        public List<Runnable> shutdownNow() {
            return List.of();
        }

        @Override
        public boolean isShutdown() {
            return false;
        }

        @Override
        public boolean isTerminated() {
            return false;
        }

        @Override
        public boolean awaitTermination(long timeout, TimeUnit unit) {
            return true;
        }
    }

    /**
     * Records every outbound call. The responder returns a {@link JsonObject} for a successful
     * response, or throws by returning a {@link RemoteApiException}/{@link IOException}.
     */
    static final class FakeTransport implements RemoteTransport {
        final List<String> paths = new ArrayList<>();
        final List<Object> bodies = new ArrayList<>();
        Function<String, Object> responder = path -> RemoteJson.object();
        int sseOpens;

        @Override
        public JsonObject post(String path, Object body) throws IOException, RemoteApiException {
            paths.add(path);
            bodies.add(body);
            Object next = responder.apply(path);
            if (next instanceof RemoteApiException e) {
                throw e;
            }
            if (next instanceof IOException e) {
                throw e;
            }
            return next instanceof JsonObject json ? json : RemoteJson.object();
        }

        @Override
        public SseConnection openSse(String instanceId, String lastEventId) {
            sseOpens++;
            return new SseConnection(new BufferedReader(new StringReader("")), lastEventId);
        }
    }

    static RemoteCredentialService credentials(FakeStore store) throws Exception {
        return credentials(store, Map.of());
    }

    static RemoteCredentialService credentials(FakeStore store, Map<String, Object> overrides) throws Exception {
        Map<String, Object> values = new HashMap<>(Map.of(
                "enable", true,
                "endpoint", "https://example.test/api/public/instance"));
        values.putAll(overrides);
        Config config = new Config(new FileConfigData(new HashMap<>(values)));
        return new RemoteCredentialService(config, store, new RemoteSecretCodec(new byte[32]));
    }

    static RemoteClient client(RemoteCredentialService credentials, RemoteTransport transport,
                               RemoteResultOutbox outbox, RpcRegistry rpc, FakeLogger logger,
                               Supplier<JsonObject> statusSupplier) {
        return client(credentials, transport, outbox, rpc, logger, statusSupplier, -1);
    }

    static RemoteClient client(RemoteCredentialService credentials, RemoteTransport transport,
                               RemoteResultOutbox outbox, RpcRegistry rpc, FakeLogger logger,
                               Supplier<JsonObject> statusSupplier, int payloadLimitOverride) {
        return new RemoteClient(credentials, transport, outbox, rpc, logger, statusSupplier,
                "2.1.0", "3.4.0", template -> template.getKey(), payloadLimitOverride,
                new DirectExecutor(), new DirectExecutor());
    }

    static JsonObject heartbeatData(int viewers, int interval) {
        JsonObject data = RemoteJson.object();
        data.addProperty("viewers", viewers);
        data.addProperty("reportIntervalMs", interval);
        data.addProperty("instanceState", viewers > 0 ? "ACTIVE" : "IDLE");
        data.addProperty("displayName", "instance-test");
        return data;
    }
}

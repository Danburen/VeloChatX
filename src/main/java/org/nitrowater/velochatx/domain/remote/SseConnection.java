package org.nitrowater.velochatx.domain.remote;

import java.io.BufferedReader;
import java.io.Closeable;
import java.io.IOException;

/** A live SSE response plus the {@code Last-Event-ID} to send on reconnect. */
public final class SseConnection implements Closeable {

    private final BufferedReader reader;
    private final String lastEventId;

    public SseConnection(BufferedReader reader, String lastEventId) {
        this.reader = reader;
        this.lastEventId = lastEventId == null ? "" : lastEventId;
    }

    public BufferedReader reader() {
        return reader;
    }

    public String lastEventId() {
        return lastEventId;
    }

    @Override
    public void close() throws IOException {
        reader.close();
    }
}

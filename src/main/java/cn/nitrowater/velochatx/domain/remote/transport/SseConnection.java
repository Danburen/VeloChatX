package cn.nitrowater.velochatx.domain.remote.transport;

import java.io.BufferedReader;
import java.io.Closeable;
import java.io.IOException;

/**
 * A live SSE response; closing it releases the underlying socket.
 */
public final class SseConnection implements Closeable {

    private final BufferedReader reader;

    public SseConnection(BufferedReader reader) {
        this.reader = reader;
    }

    public BufferedReader reader() {
        return reader;
    }

    @Override
    public void close() throws IOException {
        reader.close();
    }
}

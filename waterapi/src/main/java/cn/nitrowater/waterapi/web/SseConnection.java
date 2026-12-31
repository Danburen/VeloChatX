package cn.nitrowater.waterapi.web;

import java.io.BufferedReader;
import java.io.Closeable;
import java.io.IOException;

/**
 * A live SSE response; closing it releases the underlying socket.
 *
 * @since 2.3.0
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

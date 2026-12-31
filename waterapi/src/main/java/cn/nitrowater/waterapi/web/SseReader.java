package cn.nitrowater.waterapi.web;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Minimal Server-Sent Events decoder.
 * <p>
 * Comment lines ({@code : ping}) are ignored, multi-line {@code data} fields are joined with a
 * newline, and {@code lastEventId} is only advanced after the listener accepted a frame. Protocol
 * layers can then decide how to parse each frame's data payload.
 * </p>
 *
 * @since 2.3.0
 */
public final class SseReader {

    private final BufferedReader reader;
    private String lastEventId;

    public SseReader(BufferedReader reader, String lastEventId) {
        this.reader = reader;
        this.lastEventId = lastEventId == null ? "" : lastEventId;
    }

    public String lastEventId() {
        return lastEventId;
    }

    /**
     * Read until EOF; the caller reconnects immediately with {@link #lastEventId()}.
     */
    public void readLoop(Listener listener) throws IOException {
        String id = lastEventId;
        String event = "";
        List<String> data = new ArrayList<>();
        for (String line; (line = reader.readLine()) != null; ) {
            if (line.isEmpty()) {
                if (!data.isEmpty()) {
                    Frame frame = new Frame(id, event, String.join("\n", data));
                    if (listener.onFrame(frame) && !id.isEmpty()) {
                        lastEventId = id;
                    }
                }
                id = lastEventId;
                event = "";
                data.clear();
                continue;
            }
            if (line.charAt(0) == ':') {
                continue; // server ping
            }
            int colon = line.indexOf(':');
            String field = colon < 0 ? line : line.substring(0, colon);
            String value = colon < 0 ? "" : line.substring(colon + 1).replaceFirst("^ ", "");
            switch (field) {
                case "id" -> {
                    if (!value.isEmpty()) {
                        id = value;
                    }
                }
                case "event" -> event = value;
                case "data" -> data.add(value);
                default -> {
                    // retry: and unknown fields are deliberately ignored.
                }
            }
        }
        if (!data.isEmpty()) {
            Frame frame = new Frame(id, event, String.join("\n", data));
            if (listener.onFrame(frame) && !id.isEmpty()) {
                lastEventId = id;
            }
        }
    }

    @FunctionalInterface
    public interface Listener {
        /**
         * @return {@code false} to keep the current last-event id
         */
        boolean onFrame(Frame frame);
    }

    public record Frame(String id, String event, String data) {
    }
}

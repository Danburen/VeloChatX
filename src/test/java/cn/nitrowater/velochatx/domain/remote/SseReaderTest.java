package cn.nitrowater.velochatx.domain.remote;

import cn.nitrowater.velochatx.domain.remote.protocol.RemoteDto;
import cn.nitrowater.waterapi.utils.JsonUtil;
import cn.nitrowater.waterapi.web.SseReader;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SseReaderTest {

    @Test
    void decodesBareJsonCommandFramesAndIgnoresServerPings() throws IOException {
        String stream = """
                : ping

                id: 11
                event: command
                data: {"eventId":11,"commandId":"c-1","method":"status","params":{},"issuedAt":123}

                : ping

                id: 12
                event: command
                data: {"eventId":12,"commandId":"c-2","method":"onlinePlayers","params":{},"issuedAt":124}

                """;
        List<SseReader.Frame> frames = new ArrayList<>();
        SseReader reader = reader(stream);
        reader.readLoop(frame -> {
            frames.add(frame);
            return true;
        });

        assertEquals(2, frames.size());
        assertEquals("c-1", parse(frames.get(0)).commandId());
        assertEquals("status", parse(frames.get(0)).method());
        assertEquals("c-2", parse(frames.get(1)).commandId());
        assertEquals("12", reader.lastEventId());
    }

    @Test
    void lastEventIdAdvancesOnlyAfterTheListenerAcceptsAFrame() throws IOException {
        String stream = """
                id: 20
                event: command
                data: {"commandId":"c-3","method":"status","params":{}}

                id: 21
                event: command
                data: {"commandId":"c-4","method":"status","params":{}}

                """;
        SseReader reader = reader(stream);
        List<String> ids = new ArrayList<>();
        reader.readLoop(frame -> {
            ids.add(frame.id());
            return ids.size() > 1; // reject the first frame -> replay it after reconnect
        });
        assertEquals(List.of("20", "21"), ids);
        assertEquals("21", reader.lastEventId());
    }

    @Test
    void joinsMultilineDataAndParsesParams() throws IOException {
        String stream = """
                id: 30
                event: command
                data: {
                data:   "commandId": "c-5",
                data:   "method": "broadcast",
                data:   "params": {"message":"hello"},
                data:   "issuedAt": 1
                data: }

                """;
        List<SseReader.Frame> frames = new ArrayList<>();
        reader(stream).readLoop(frames::add);

        assertEquals(1, frames.size());
        RemoteDto.CommandFrame frame = RemoteDto.parseCommandFrame(frames.get(0).data());
        assertEquals("c-5", frame.commandId());
        assertEquals("broadcast", frame.method());
        assertEquals("hello", JsonUtil.string(frame.params(), "message", ""));
        assertEquals(1L, frame.issuedAt());
    }

    private static SseReader reader(String stream) {
        return new SseReader(new BufferedReader(new StringReader(stream)), "");
    }

    private static RemoteDto.CommandFrame parse(SseReader.Frame frame) {
        return RemoteDto.parseCommandFrame(frame.data());
    }
}

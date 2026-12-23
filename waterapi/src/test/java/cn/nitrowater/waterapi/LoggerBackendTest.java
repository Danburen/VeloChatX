package cn.nitrowater.waterapi;

import cn.nitrowater.waterapi.common.AnsiColor;
import cn.nitrowater.waterapi.domain.logger.JavaLoggerServiceImpl;
import cn.nitrowater.waterapi.domain.logger.JulLoggerBackend;
import cn.nitrowater.waterapi.domain.spi.LoggerBackend;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the platform logger backend abstraction.
 */
class LoggerBackendTest {

    private static final char ESC = (char) 27;

    private static final class RecordingBackend implements LoggerBackend {
        private final boolean ansi;
        private final List<String> info = new ArrayList<>();
        private final List<String> warning = new ArrayList<>();
        private final List<String> error = new ArrayList<>();

        private RecordingBackend(boolean ansi) {
            this.ansi = ansi;
        }

        @Override
        public void info(String message) {
            info.add(message);
        }

        @Override
        public void warning(String message) {
            warning.add(message);
        }

        @Override
        public void error(String message) {
            error.add(message);
        }

        @Override
        public boolean supportsAnsiColor() {
            return ansi;
        }
    }

    @Test
    void routesAllLevelsToPlatformBackend() {
        RecordingBackend backend = new RecordingBackend(true);
        JavaLoggerServiceImpl service = new JavaLoggerServiceImpl(backend);
        service.setMessageColorParseMode(true);

        service.info("\u00A76hello\u00A7r");
        service.warning("careful");
        service.error("boom");

        assertEquals(1, backend.info.size());
        assertTrue(backend.info.get(0).contains(AnsiColor.GOLD.code()));
        assertEquals(List.of("careful"), backend.warning);
        assertEquals(List.of("boom"), backend.error);
    }

    @Test
    void backendWithoutAnsiSupportStripsColorsAndWrapping() {
        RecordingBackend backend = new RecordingBackend(false);
        JavaLoggerServiceImpl service = new JavaLoggerServiceImpl(backend);

        service.info(AnsiColor.GREEN.code() + "banner line" + AnsiColor.RESET.code());
        service.autoLogMessageWithColor("\u00A7aok\u00A7r all green", AnsiColor.GREEN);

        assertEquals(List.of("banner line", "ok all green"), backend.info);
        assertFalse(backend.info.get(0).indexOf(ESC) >= 0, "ANSI must be stripped without support");
    }

    @Test
    void bannerLinesUseTheSameColorGateAsNormalLogs() {
        RecordingBackend backend = new RecordingBackend(true);
        JavaLoggerServiceImpl service = new JavaLoggerServiceImpl(backend);
        service.setMessageColorParseMode(false);

        service.info(AnsiColor.GREEN.code() + "banner line" + AnsiColor.RESET.code());

        assertEquals(List.of("banner line"), backend.info);
    }

    @Test
    void debugIsForwardedOnlyWhenEnabled() {
        RecordingBackend backend = new RecordingBackend(true);
        JavaLoggerServiceImpl service = new JavaLoggerServiceImpl(backend);

        service.debug("hidden");
        service.setDebugMode(true);
        service.debug("shown");

        assertEquals(List.of("[DEBUG]shown"), backend.info);
    }

    @Test
    void julFallbackForwardsToUnderlyingLogger() {
        List<LogRecord> records = new ArrayList<>();
        Logger logger = Logger.getLogger("test.backend." + System.nanoTime());
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            @Override
            public void publish(LogRecord record) {
                records.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });

        JulLoggerBackend backend = new JulLoggerBackend(logger, true);
        JavaLoggerServiceImpl service = new JavaLoggerServiceImpl(backend);
        service.error("boom");

        assertEquals(1, records.size());
        assertEquals(Level.SEVERE, records.get(0).getLevel());
        assertEquals("boom", records.get(0).getMessage());
        assertSame(logger, service.getLogger());
    }

    @Test
    void nonJulBackendDoesNotLeakPlatformLogger() {
        JavaLoggerServiceImpl service = new JavaLoggerServiceImpl(new RecordingBackend(true));
        assertNull(service.getLogger());
    }
}

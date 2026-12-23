package cn.nitrowater.waterapi;

import cn.nitrowater.waterapi.common.AnsiColor;
import cn.nitrowater.waterapi.domain.banner.BannerContext;
import cn.nitrowater.waterapi.domain.banner.ConsoleBannerService;
import cn.nitrowater.waterapi.domain.infra.io.Storage;
import cn.nitrowater.waterapi.domain.infra.io.file.FileSystemAccessor;
import cn.nitrowater.waterapi.domain.infra.io.resource.JarResourceAccessor;
import cn.nitrowater.waterapi.domain.kernel.application.BannerContextProvider;
import cn.nitrowater.waterapi.domain.logger.JavaLoggerServiceImpl;
import cn.nitrowater.waterapi.domain.spi.ConsoleOutput;
import cn.nitrowater.waterapi.domain.spi.LoggerBackend;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Banner output tests: visible lines go to the platform console output one at a time without the
 * plugin logger prefix, falling back to the logger when no console output is available. Blank and
 * color-only lines are skipped and the shared color gate applies in both paths.
 */
class ConsoleBannerServiceTest {

    private static final class RecordingBackend implements LoggerBackend {
        private final boolean ansi;
        private final List<String> info = new ArrayList<>();

        private RecordingBackend(boolean ansi) {
            this.ansi = ansi;
        }

        @Override
        public void info(String message) {
            info.add(message);
        }

        @Override
        public void warning(String message) {
            info.add("WARN:" + message);
        }

        @Override
        public void error(String message) {
            info.add("ERROR:" + message);
        }

        @Override
        public boolean supportsAnsiColor() {
            return ansi;
        }
    }

    private static final class RecordingConsoleOutput implements ConsoleOutput {
        private final List<String> lines = new ArrayList<>();

        @Override
        public void sendLine(String message) {
            lines.add(message);
        }
    }

    private static Storage storage() {
        return new Storage(
                new FileSystemAccessor(),
                new JarResourceAccessor(ConsoleBannerServiceTest.class.getClassLoader()),
                new File("build/tmp/banner-test")
        );
    }

    private static BannerContext context() {
        return BannerContextProvider.builder()
                .pluginName("VeloChatX")
                .version("2.1.1")
                .author("danburen")
                .build();
    }

    @Test
    void skipsBlankAndColorOnlyLinesAndWritesLegacyColorsToConsoleOutput() {
        RecordingBackend backend = new RecordingBackend(true);
        JavaLoggerServiceImpl service = new JavaLoggerServiceImpl(backend);
        service.setMessageColorParseMode(true);
        RecordingConsoleOutput console = new RecordingConsoleOutput();

        new ConsoleBannerService(service, storage(), console, "banner-test.txt")
                .showBanner("VeloChatX", context());

        assertTrue(backend.info.isEmpty(), "banner must bypass the plugin logger when console output is available");
        assertEquals(2, console.lines.size(), "only visible lines should be output: " + console.lines);
        assertEquals("\u00A72  VeloChatX v2.1.1\u00A7r", console.lines.get(0));
        assertEquals("by danburen", console.lines.get(1));
    }

    @Test
    void bannerConsoleOutputFollowsLoggerColorGate() {
        RecordingBackend backend = new RecordingBackend(true);
        JavaLoggerServiceImpl service = new JavaLoggerServiceImpl(backend);
        service.setMessageColorParseMode(false);
        RecordingConsoleOutput console = new RecordingConsoleOutput();

        new ConsoleBannerService(service, storage(), console, "banner-test.txt")
                .showBanner("VeloChatX", context());

        assertEquals(List.of("  VeloChatX v2.1.1", "by danburen"), console.lines);
        assertFalse(console.lines.get(0).contains("\u001B"));
        assertFalse(console.lines.get(0).contains("\u00A7"));
    }

    @Test
    void stripsColorsWhenBackendDoesNotSupportThem() {
        RecordingBackend backend = new RecordingBackend(false);
        JavaLoggerServiceImpl service = new JavaLoggerServiceImpl(backend);
        RecordingConsoleOutput console = new RecordingConsoleOutput();

        new ConsoleBannerService(service, storage(), console, "banner-test.txt")
                .showBanner("VeloChatX", context());

        assertEquals(List.of("  VeloChatX v2.1.1", "by danburen"), console.lines);
    }

    @Test
    void sendsSingleIdentityLineToConsoleWhenResourceIsMissing() {
        RecordingBackend backend = new RecordingBackend(true);
        JavaLoggerServiceImpl service = new JavaLoggerServiceImpl(backend);
        RecordingConsoleOutput console = new RecordingConsoleOutput();

        new ConsoleBannerService(service, storage(), console, "missing-banner.txt")
                .showBanner("VeloChatX", context());

        assertEquals(List.of("VeloChatX v2.1.1 by danburen"), console.lines);
        assertTrue(backend.info.isEmpty());
    }

    @Test
    void fallsBackToLoggerWhenNoConsoleOutputIsProvided() {
        RecordingBackend backend = new RecordingBackend(true);
        JavaLoggerServiceImpl service = new JavaLoggerServiceImpl(backend);
        service.setMessageColorParseMode(true);

        new ConsoleBannerService(service, storage(), "banner-test.txt")
                .showBanner("VeloChatX", context());

        assertEquals(2, backend.info.size(), "only visible lines should be logged: " + backend.info);
        assertEquals(
                AnsiColor.GREEN.code() + "  VeloChatX v2.1.1" + AnsiColor.RESET.code(),
                backend.info.get(0)
        );
        assertEquals("by danburen", backend.info.get(1));
    }
}

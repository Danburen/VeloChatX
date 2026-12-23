package cn.nitrowater.waterapi;

import cn.nitrowater.waterapi.common.AnsiColor;
import cn.nitrowater.waterapi.domain.banner.BannerContext;
import cn.nitrowater.waterapi.domain.banner.ConsoleBannerService;
import cn.nitrowater.waterapi.domain.infra.io.Storage;
import cn.nitrowater.waterapi.domain.infra.io.file.FileSystemAccessor;
import cn.nitrowater.waterapi.domain.infra.io.resource.JarResourceAccessor;
import cn.nitrowater.waterapi.domain.kernel.application.BannerContextProvider;
import cn.nitrowater.waterapi.domain.logger.JavaLoggerServiceImpl;
import cn.nitrowater.waterapi.domain.spi.LoggerBackend;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Banner output tests: each visible line goes through {@link JavaLoggerServiceImpl} one at a time,
 * blank/color-only lines are skipped and the logger's ANSI gate applies to banner lines as well.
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
    void skipsBlankAndColorOnlyLinesAndKeepsLineColorState() {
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

    @Test
    void bannerFollowsLoggerColorGate() {
        RecordingBackend backend = new RecordingBackend(true);
        JavaLoggerServiceImpl service = new JavaLoggerServiceImpl(backend);
        service.setMessageColorParseMode(false);

        new ConsoleBannerService(service, storage(), "banner-test.txt")
                .showBanner("VeloChatX", context());

        assertEquals(List.of("  VeloChatX v2.1.1", "by danburen"), backend.info);
        assertFalse(backend.info.get(0).contains("\u001B"));
    }

    @Test
    void stripsAnsiWhenBackendDoesNotSupportIt() {
        RecordingBackend backend = new RecordingBackend(false);
        JavaLoggerServiceImpl service = new JavaLoggerServiceImpl(backend);

        new ConsoleBannerService(service, storage(), "banner-test.txt")
                .showBanner("VeloChatX", context());

        assertEquals(List.of("  VeloChatX v2.1.1", "by danburen"), backend.info);
    }

    @Test
    void logsSingleIdentityLineWhenResourceIsMissing() {
        RecordingBackend backend = new RecordingBackend(true);
        JavaLoggerServiceImpl service = new JavaLoggerServiceImpl(backend);

        new ConsoleBannerService(service, storage(), "missing-banner.txt")
                .showBanner("VeloChatX", context());

        assertEquals(List.of("VeloChatX v2.1.1 by danburen"), backend.info);
    }
}

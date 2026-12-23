package cn.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import cn.nitrowater.waterapi.common.AnsiColor;
import cn.nitrowater.waterapi.domain.logger.JavaLoggerServiceImpl;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Console color rendering tests for {@link JavaLoggerServiceImpl}.
 * <p>
 * Every log line must leave the logger free of raw Minecraft section-sign color codes: they are
 * either converted to ANSI (color parse mode on) or stripped (mode off). Plain messages must stay
 * byte-identical so ordinary log lines are not polluted with a trailing ANSI RESET.
 * </p>
 */
class JavaLoggerColorConversionTest {

    private static final char ESC = (char) 27;

    /** Captures the messages actually handed to the {@link Logger}. */
    private static final class CapturingHandler extends Handler {
        private final List<String> messages = new ArrayList<>();

        @Override
        public void publish(LogRecord record) {
            messages.add(record.getMessage());
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }

        String only() {
            assertEquals(1, messages.size(), "expected exactly one log line, got: " + messages);
            return messages.get(0);
        }
    }

    private static final AtomicInteger LOGGER_SEQ = new AtomicInteger();

    /** Builds a service whose output is captured instead of printed. */
    private static JavaLoggerServiceImpl newCapturingService(CapturingHandler handler) {
        Logger logger = Logger.getLogger("test.color." + LOGGER_SEQ.incrementAndGet());
        logger.setUseParentHandlers(false);
        JavaLoggerServiceImpl service = new JavaLoggerServiceImpl(logger);
        // Attached after construction so a potential "Ansi support not detected" line is not captured.
        logger.addHandler(handler);
        return service;
    }

    private static boolean hasAnsiEscape(String text) {
        return text.indexOf(ESC) >= 0;
    }

    @Test
    void convertsSectionCodesToAnsiWhenColorParseEnabled() {
        CapturingHandler handler = new CapturingHandler();
        JavaLoggerServiceImpl service = newCapturingService(handler);
        assumeTrue(service.isTerminalAnsiColorSupported(), "terminal without ANSI support");
        service.setMessageColorParseMode(true);

        service.info("[§6登录频道§r] default cognaris : 1234");

        String rendered = handler.only();
        assertFalse(rendered.contains("§"), "raw section code leaked into the log: " + rendered);
        assertTrue(rendered.contains(AnsiColor.GOLD.code()), "section-6 was not converted to ANSI gold");
        assertTrue(rendered.contains(AnsiColor.RESET.code()), "converted line must end with a RESET");
        assertTrue(rendered.contains("cognaris : 1234"), "message text must be preserved");
    }

    @Test
    void stripsSectionCodesWhenColorParseDisabled() {
        CapturingHandler handler = new CapturingHandler();
        JavaLoggerServiceImpl service = newCapturingService(handler);
        service.setMessageColorParseMode(false);

        service.warning("§c(-)§r default Hachett left [skyblock]");

        String rendered = handler.only();
        assertFalse(rendered.contains("§"), "section codes must be stripped when conversion is off");
        assertFalse(hasAnsiEscape(rendered), "ANSI escape leaked when conversion is off");
        assertEquals("(-) default Hachett left [skyblock]", rendered);
    }

    @Test
    void plainMessagesAreNotPollutedWithReset() {
        CapturingHandler handler = new CapturingHandler();
        JavaLoggerServiceImpl service = newCapturingService(handler);
        assumeTrue(service.isTerminalAnsiColorSupported(), "terminal without ANSI support");
        service.setMessageColorParseMode(true);

        service.info("VeloChatX v2.1.0 by danburen");

        assertEquals("VeloChatX v2.1.0 by danburen", handler.only(),
                "plain log lines must stay byte-identical");
    }

    @Test
    void alreadyConvertedAnsiIsPassedThroughUntouched() {
        CapturingHandler handler = new CapturingHandler();
        JavaLoggerServiceImpl service = newCapturingService(handler);
        assumeTrue(service.isTerminalAnsiColorSupported(), "terminal without ANSI support");
        service.setMessageColorParseMode(true);

        String preRendered = AnsiColor.GOLD.code() + "skyblock" + AnsiColor.RESET.code();
        service.info(preRendered);

        assertEquals(preRendered, handler.only(), "pre-converted messages must not be re-wrapped");
    }

    @Test
    void formattedOverloadsRenderColorsToo() {
        CapturingHandler handler = new CapturingHandler();
        JavaLoggerServiceImpl service = newCapturingService(handler);
        assumeTrue(service.isTerminalAnsiColorSupported(), "terminal without ANSI support");
        service.setMessageColorParseMode(true);

        service.warning("[Broadcast] §a(+)§r {0} joined {1}", "cognaris", "lobby");

        String rendered = handler.only();
        assertFalse(rendered.contains("§"), "raw section code leaked into the formatted log line");
        assertTrue(rendered.contains(AnsiColor.GREEN.code()), "section-a was not converted to ANSI green");
        assertTrue(rendered.contains("cognaris joined lobby"), "MessageFormat args must be applied");
    }

    @Test
    void logMessageBehavesExactlyLikeInfo() {
        CapturingHandler handler = new CapturingHandler();
        JavaLoggerServiceImpl service = newCapturingService(handler);
        assumeTrue(service.isTerminalAnsiColorSupported(), "terminal without ANSI support");
        service.setMessageColorParseMode(true);

        service.logMessage("§e[TimedBroadcast]§r vote now");

        String viaLogMessage = handler.only();
        assertFalse(viaLogMessage.contains("§"), "logMessage must go through the same gate: " + viaLogMessage);
        assertTrue(viaLogMessage.contains(AnsiColor.YELLOW.code()), "section-e must become ANSI yellow");

        CapturingHandler infoHandler = new CapturingHandler();
        JavaLoggerServiceImpl infoService = newCapturingService(infoHandler);
        infoService.setMessageColorParseMode(true);
        infoService.info("§e[TimedBroadcast]§r vote now");

        assertEquals(infoHandler.only(), viaLogMessage,
                "logMessage and info must produce byte-identical output (single gate)");
    }

    @Test
    void logMessageStripsWhenColorParseDisabled() {
        CapturingHandler handler = new CapturingHandler();
        JavaLoggerServiceImpl service = newCapturingService(handler);
        service.setMessageColorParseMode(false);

        service.logMessage("§b[Channel]§r hello");

        assertEquals("[Channel] hello", handler.only(),
                "logMessage must strip § codes when conversion is off");
    }

    @Test
    void autoLogMessageWithColorWrapsSeverityColorAfterConversion() {
        CapturingHandler handler = new CapturingHandler();
        JavaLoggerServiceImpl service = newCapturingService(handler);
        assumeTrue(service.isTerminalAnsiColorSupported(), "terminal without ANSI support");
        service.setMessageColorParseMode(true);

        service.autoLogMessageWithColor("§6plugin update done§r", AnsiColor.GREEN);

        String rendered = handler.only();
        assertFalse(rendered.contains("§"), "raw section code leaked: " + rendered);
        assertTrue(rendered.startsWith(AnsiColor.GREEN.code()), "message must be wrapped in the severity color");
        assertTrue(rendered.contains(AnsiColor.GOLD.code()), "embedded §6 must still be converted");
        assertTrue(rendered.contains("plugin update done"), "message text must be preserved");
        assertTrue(rendered.endsWith(AnsiColor.RESET.code()), "line must end with RESET");
    }

    @Test
    void autoLogMessageWithColorStripsWhenColorParseDisabled() {
        CapturingHandler handler = new CapturingHandler();
        JavaLoggerServiceImpl service = newCapturingService(handler);
        service.setMessageColorParseMode(false);

        service.autoLogMessageWithColor("§aok§r all green", AnsiColor.GREEN);

        String rendered = handler.only();
        assertEquals("ok all green", rendered,
                "no color wrapping and no § codes when conversion is off");
        assertFalse(hasAnsiEscape(rendered), "ANSI must not leak when conversion is off");
    }

    @Test
    void renderForConsoleConvertsAnsiToLegacyWhenColorParseEnabled() {
        JavaLoggerServiceImpl service = newCapturingService(new CapturingHandler());
        assumeTrue(service.isTerminalAnsiColorSupported(), "terminal without ANSI support");
        service.setMessageColorParseMode(true);

        String line = AnsiColor.GREEN.code() + "banner" + AnsiColor.RESET.code();

        assertEquals("\u00A72banner\u00A7r", service.renderForConsole(line));
        assertFalse(service.renderForConsole(line).contains(String.valueOf(ESC)));
    }

    @Test
    void renderForConsoleStripsColorsWhenColorParseDisabled() {
        JavaLoggerServiceImpl service = newCapturingService(new CapturingHandler());
        service.setMessageColorParseMode(false);

        String line = AnsiColor.GREEN.code() + "banner" + AnsiColor.RESET.code();

        assertEquals("banner", service.renderForConsole(line));
    }
}

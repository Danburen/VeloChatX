package cn.nitrowater.waterapi.domain.logger;

import lombok.Getter;
import cn.nitrowater.waterapi.common.AnsiColor;
import cn.nitrowater.waterapi.domain.spi.LoggerBackend;
import cn.nitrowater.waterapi.utils.Colors;

import java.text.MessageFormat;
import java.util.logging.Logger;
import java.util.regex.Pattern;

@Getter
public class JavaLoggerServiceImpl implements LoggerService {
    private final LoggerBackend backend;
    private boolean parseAnsiColorEnable = true;
    private boolean debugEnabled = false;

    private final boolean isTerminalAnsiColorSupported;

    private static final Pattern CHAT_COLOR_PATTERN = Pattern.compile("\u00A7[0-9a-fA-Fr]");
    private static final Pattern ANSI_PATTERN = Pattern.compile(
            "\\x1b\\[[0-9;]*[a-zA-Z]"  // ESC[...m style
    );

    /**
     * Create a service around a platform logger backend.
     *
     * @param backend platform logger backend
     */
    public JavaLoggerServiceImpl(LoggerBackend backend) {
        if (backend == null) {
            throw new IllegalArgumentException("backend must not be null");
        }
        this.backend = backend;
        boolean ansiSupported = backend.supportsAnsiColor();
        this.isTerminalAnsiColorSupported = ansiSupported;
        this.parseAnsiColorEnable = ansiSupported;
        if (!ansiSupported && backend instanceof JulLoggerBackend julBackend) {
            julBackend.getLogger().info("Ansi support not detected, using default");
        }
    }

    /**
     * Legacy constructor using the JUL fallback backend.
     *
     * @param loggerName logger name
     * @deprecated Provide a platform {@link LoggerBackend} instead.
     */
    @Deprecated(since = "2.2.0", forRemoval = false)
    public JavaLoggerServiceImpl(String loggerName) {
        this(new JulLoggerBackend(loggerName));
    }

    /**
     * Legacy constructor using the JUL fallback backend.
     *
     * @param logger underlying JUL logger
     * @deprecated Provide a platform {@link LoggerBackend} instead.
     */
    @Deprecated(since = "2.2.0", forRemoval = false)
    public JavaLoggerServiceImpl(Logger logger) {
        this(new JulLoggerBackend(logger));
    }

    /**
     * Get the underlying JUL logger when the backend is JUL-based.
     *
     * @return the JUL logger, or {@code null} for non-JUL platform backends
     * @deprecated Platform-specific detail; use the {@link LoggerBackend} through the platform adapter.
     */
    @Override
    @Deprecated(since = "2.2.0", forRemoval = false)
    public Logger getLogger() {
        if (backend instanceof JulLoggerBackend julBackend) {
            return julBackend.getLogger();
        }
        return null;
    }

    @Override
    public void info(String message) {
        backend.info(renderForLog(message));
    }

    @Override
    public void warning(String message) {
        backend.warning(renderForLog(message));
    }

    @Override
    public void error(String message) {
        backend.error(renderForLog(message));
    }

    /**
     * Render a raw log line for the terminal so Minecraft color codes are never printed as-is.
     * <p>While color parsing is enabled (see {@link #setMessageColorParseMode(Boolean)}) embedded
     * {@code section-sign} codes are converted to their ANSI equivalent; while it is disabled they
     * are stripped together with any ANSI escape, so a plain-text log stays plain.</p>
     * <p>The conversion only runs when the message actually carries {@code section-sign} codes,
     * which keeps ordinary log lines byte-identical (no trailing RESET) and makes the method
     * idempotent for messages that were converted by the caller already.</p>
     *
     * @param message raw message (may be {@code null})
     * @return message safe to hand to the backend
     */
    private String renderForLog(String message) {
        if (message == null || message.isEmpty()) {
            return message;
        }
        if (parseAnsiColorEnable) {
            // Single color gate shared with the rest of the codebase.
            return CHAT_COLOR_PATTERN.matcher(message).find() ? Colors.parseColorToAnsi(message) : message;
        }
        return ANSI_PATTERN.matcher(CHAT_COLOR_PATTERN.matcher(message).replaceAll("")).replaceAll("");
    }

    @Override
    public void logMessage(String message) {
        // The color gate lives in renderForLog only - logMessage is the same output as info().
        info(message);
    }

    @Override
    public void autoLogMessageWithColor(String message, AnsiColor color) {
        // Render embedded colors first, then wrap the whole line with the severity color.
        String rendered = renderForLog(message);
        backend.info(parseAnsiColorEnable ? colorTextWithAnsi(rendered, color) : rendered);
    }

    @Override
    public void warning(String template, Object... args) {
        String formattedMessage = MessageFormat.format(template, args);
        warning(formattedMessage);
    }

    @Override
    public void debug(String template, Object... args) {
        if (!debugEnabled) return;
        String formattedMessage = MessageFormat.format(template, args);
        debug(formattedMessage);
    }

    @Override
    public void info(String template, Object... args) {
        String formattedMessage = MessageFormat.format(template, args);
        info(formattedMessage);
    }

    @Override
    public void debug(String message) {
        if (!debugEnabled) return;
        backend.info("[DEBUG]" + renderForLog(message));
    }

    @Override
    public void setDebugMode(Boolean debug) {
        this.debugEnabled = Boolean.TRUE.equals(debug);
    }

    @Override
    public void setMessageColorParseMode(Boolean messageColorParseMode) {
        this.parseAnsiColorEnable = Boolean.TRUE.equals(messageColorParseMode)
                && isTerminalAnsiColorSupported;
    }

    /**
     * Color the text with ANSI color codes. If the color is RAINBOW, it applies a rainbow gradient
     * to each character in the message.
     * <p>Will overwrite original color in text (replace chat color parsing).</p>
     *
     * @param message message
     * @param color   {@link AnsiColor} color
     * @return colored text
     */
    private String colorTextWithAnsi(String message, AnsiColor color) {
        if (color.equals(AnsiColor.RAINBOW)) {
            StringBuilder rainbowText = new StringBuilder();
            int length = message.length();

            for (int i = 0; i < length; i++) {
                float hue = (i * 360.0f) / length;
                int rgb = java.awt.Color.HSBtoRGB(hue / 360f, 1.0f, 1.0f);
                // ANSI true color: \u001B[38;2;R;G;Bm
                String ansiColorCode = String.format("\u001B[38;2;%d;%d;%dm",
                        (rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF);
                rainbowText.append(ansiColorCode).append(message.charAt(i));
            }
            return rainbowText.toString();
        }
        return color + message + AnsiColor.RESET;
    }
}

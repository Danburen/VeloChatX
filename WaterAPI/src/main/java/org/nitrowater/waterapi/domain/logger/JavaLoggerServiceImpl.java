package org.nitrowater.waterapi.domain.logger;

import lombok.Getter;
import org.nitrowater.waterapi.common.AnsiColor;
import org.nitrowater.waterapi.utils.Colors;

import java.text.MessageFormat;
import java.util.logging.Logger;
import java.util.regex.Pattern;

@Getter
public class JavaLoggerServiceImpl implements LoggerService {
    @Getter
    private final Logger logger;

    private boolean parseAnsiColorEnable = true;
    private boolean debugEnabled = false;

    private final boolean isTerminalAnsiColorSupported;

    private static final Pattern CHAT_COLOR_PATTERN = Pattern.compile("§[0-9a-fA-Fr]");
    private static final Pattern ANSI_PATTERN = Pattern.compile(
            "\\x1b\\[[0-9;]*[a-zA-Z]"  // ESC[...m 格式
    );

    public JavaLoggerServiceImpl(String loggerName){
        this(Logger.getLogger(loggerName));
    }

    public JavaLoggerServiceImpl(Logger logger){
        this.logger = logger;
        boolean ansiSupported = detectAnsiSupport();
        this.isTerminalAnsiColorSupported = ansiSupported;
        this.parseAnsiColorEnable = ansiSupported;
        if(! ansiSupported){
            logger.info("Ansi support not detected, using default");
        }
    }

    @Override
    public void info(String message){
        if(logger == null) throw new RuntimeException("Logger hasn't been initialized.");
        logger.info(renderForLog(message));
    }

    @Override
    public void warning(String message){
        if(logger == null) throw new RuntimeException("Logger hasn't been initialized.");
        logger.warning(renderForLog(message));
    }

    @Override
    public void error(String message) {
        if (logger == null) throw new RuntimeException("Logger hasn't been initialized.");
        logger.severe(renderForLog(message));
    }

    /**
     * Render a raw log line for the terminal so Minecraft color codes are never printed as-is.
     * <p>While color parsing is enabled (see {@link #setMessageColorParseMode(Boolean)}) embedded
     * {@code §} codes are converted to their ANSI equivalent; while it is disabled they are
     * stripped together with any ANSI escape, so a plain-text log stays plain.</p>
     * <p>The conversion only runs when the message actually carries {@code §} codes, which keeps
     * ordinary log lines byte-identical (no trailing RESET) and makes the method idempotent for
     * messages that were converted by the caller already.</p>
     *
     * @param message raw message (may be {@code null})
     * @return message safe to hand to the {@link Logger}
     */
    private String renderForLog(String message) {
        if (message == null || message.isEmpty()) {
            return message;
        }
        if (parseAnsiColorEnable) {
            // Colors.parseColorToAnsi is THE § -> ANSI implementation; the logger only decides
            // when to apply it (single gate, algorithm shared with the rest of the codebase).
            return CHAT_COLOR_PATTERN.matcher(message).find() ? Colors.parseColorToAnsi(message) : message;
        }
        return filterAllColor(message);
    }

    @Override
    public void logMessage(String message) {
        // The color gate lives in renderForLog only - logMessage is the same output as info().
        info(message);
    }


    @Override
    public void autoLogMessageWithColor(String message, AnsiColor color){
        // Single gate: renderForLog converts embedded § codes (or strips them when the mode is
        // off), then the severity color is wrapped around the already-rendered text, so messages
        // coming from the language files render their own colors instead of raw § codes.
        String rendered = renderForLog(message);
        logger.info(parseAnsiColorEnable ? colorTextWithAnsi(rendered, color) : rendered);
    }

    @Override
    public void warning(String template, Object... args) {
        String formattedMessage = MessageFormat.format(template, args);
        warning(formattedMessage);
    }

    @Override
    public void debug(String template, Object... args) {
        if(! debugEnabled) return;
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
        if(! debugEnabled) return;
        logger.info("[DEBUG]" + renderForLog(message));
    }

    @Override
    public void setDebugMode(Boolean debug) {
        this.debugEnabled = debug;
    }

    @Override
    public void setMessageColorParseMode(Boolean messageColorParseMode) {
        this.parseAnsiColorEnable = messageColorParseMode && isTerminalAnsiColorSupported;
    }



    /**
     * Color the text with ANSI color codes. If the color getBoolean RAINBOW, it will apply a rainbow gradient to each character in the message.
     * <p>will overwrite original color in text(replace chatcolor parsing)</p>
     * @param message       message
     * @param color         {@link AnsiColor} color
     * @return  colored
     */
    private String colorTextWithAnsi(String message, AnsiColor color){
        if(color.equals(AnsiColor.RAINBOW)){
            StringBuilder rainbowText = new StringBuilder();
            int length = message.length();

            for (int i = 0; i < length; i++) {
                String ansiColorCode = getAnsiRainbow(i, length); // get the color of each char
                rainbowText.append(ansiColorCode).append(message.charAt(i)); // color the char
            }
            return rainbowText.toString();
        }
        return color + message + AnsiColor.RESET;
    }

    private static String getAnsiRainbow(int index, int length) {
        float hue = (index * 360.0f) / length;
        // HSB → RGB
        int rgb = java.awt.Color.HSBtoRGB(hue / 360f, 1.0f, 1.0f);
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        // ANSI true color: \u001B[38;2;R;G;Bm
        return String.format("\u001B[38;2;%d;%d;%dm", r, g, b);
    }


    private static boolean detectAnsiSupport() {
        // Explicit terminal signals (Windows Terminal, ConEmu, ANSICON, modern *nix terms).
        if (isSet(System.getenv("COLORTERM"))) return true;
        if (isSet(System.getenv("WT_SESSION"))) return true;
        if (isSet(System.getenv("ANSICON"))) return true;
        if ("ON".equalsIgnoreCase(System.getenv("ConEmuANSI"))) return true;
        if (isSet(System.getenv("TERM_PROGRAM"))) return true;
        String term = System.getenv("TERM");
        if (isSet(term) && !"dumb".equalsIgnoreCase(term)) return true;
        // A real console is a strong positive signal.
        if (System.console() != null) return true;
        // Windows 10+ conhost and terminals support ANSI even without the signals above.
        String os = System.getProperty("os.name", "").toLowerCase();
        return os.contains("win");
    }

    private static boolean isSet(String value) {
        return value != null && !value.isBlank();
    }

    private String filterAllColor(String input){
        return ANSI_PATTERN
                .matcher(
                        CHAT_COLOR_PATTERN.matcher(input).replaceAll("")
                ).replaceAll("");
    }
}

package cn.nitrowater.waterapi.domain.logger;

/**
 * Shared fallback detection for terminal ANSI color support.
 * <p>
 * Platform adapters may override the result through their constructor when the platform exposes a
 * more accurate signal. The detection here mirrors the historical behavior of the JUL logger
 * implementation.
 * </p>
 *
 * @since 2.2.0
 * @author Danburen
 */
public final class AnsiSupport {

    private AnsiSupport() {
    }

    /**
     * Detect whether the current console most likely supports ANSI color escapes.
     *
     * @return {@code true} when ANSI output should be enabled by default
     */
    public static boolean isSupported() {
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
}

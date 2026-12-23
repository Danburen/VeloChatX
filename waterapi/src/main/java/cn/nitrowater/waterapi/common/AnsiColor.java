package cn.nitrowater.waterapi.common;

public enum AnsiColor {
    // Spring-style names (recommended for banner/templates)
    DEFAULT("\u001B[39m"),
    BLACK("\u001B[30m"),
    RED("\u001B[31m"),
    GREEN("\u001B[32m"),
    YELLOW("\u001B[33m"),
    BLUE("\u001B[34m"),
    MAGENTA("\u001B[35m"),
    CYAN("\u001B[36m"),
    WHITE("\u001B[37m"),
    BRIGHT_BLACK("\u001B[90m"),
    BRIGHT_RED("\u001B[91m"),
    BRIGHT_GREEN("\u001B[92m"),
    BRIGHT_YELLOW("\u001B[93m"),
    BRIGHT_BLUE("\u001B[94m"),
    BRIGHT_MAGENTA("\u001B[95m"),
    BRIGHT_CYAN("\u001B[96m"),
    BRIGHT_WHITE("\u001B[97m"),

    // Legacy Minecraft-style names kept for compatibility
    DARK_BLUE("\u001B[34m"),
    DARK_GREEN("\u001B[32m"),
    DARK_AQUA("\u001B[36m"),
    DARK_RED("\u001B[31m"),
    DARK_PURPLE("\u001B[35m"),
    GOLD("\u001B[33m"),
    GRAY("\u001B[37m"),
    DARK_GRAY("\u001B[90m"),
    AQUA("\u001B[96m"),
    LIGHT_PURPLE("\u001B[95m"),

    // Styles / control
    RESET("\u001B[0m"),
    BOLD("\u001B[1m"),
    ITALIC("\u001B[3m"),
    UNDERLINE("\u001B[4m"),
    RAINBOW(null);

    private final String code;

    AnsiColor(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    @Override
    public String toString() {
        return code;
    }
}

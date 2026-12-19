package org.nitrowater.waterapi.common;

import java.util.HashMap;
import java.util.Map;

public enum ChatColor {
    BLACK('0', AnsiColor.BLACK),
    DARK_BLUE('1', AnsiColor.DARK_BLUE),
    DARK_GREEN('2', AnsiColor.DARK_GREEN),
    DARK_AQUA('3', AnsiColor.DARK_AQUA),
    DARK_RED('4', AnsiColor.DARK_RED),
    DARK_PURPLE('5', AnsiColor.DARK_PURPLE),
    GOLD('6', AnsiColor.GOLD),
    GRAY('7', AnsiColor.GRAY),
    DARK_GRAY('8', AnsiColor.DARK_GRAY),
    BLUE('9', AnsiColor.BLUE),
    GREEN('a', AnsiColor.GREEN),
    AQUA('b', AnsiColor.AQUA),
    RED('c', AnsiColor.RED),
    LIGHT_PURPLE('d', AnsiColor.LIGHT_PURPLE),
    YELLOW('e', AnsiColor.YELLOW),
    WHITE('f', AnsiColor.WHITE),
    RESET('r', AnsiColor.RESET),;

    private final char code;
    private final AnsiColor ansi;

    ChatColor(char code, AnsiColor ansi) {
        this.code = code;
        this.ansi = ansi;
    }

    public char code() {
        return code;
    }

    public String bukkit() {
        return "§" + code;
    }

    public AnsiColor ansi() {
        return ansi;
    }

    public String ansiCode() {
        return ansi.code();
    }

    @Override
    public String toString() {
        return bukkit();
    }

    private static final Map<Character, ChatColor> BY_CODE = new HashMap<>();

    static {
        for (ChatColor c : values()) {
            BY_CODE.put(c.code, c);
        }
    }

    public static ChatColor fromCode(char code) {
        return BY_CODE.getOrDefault(code, RESET);
    }

    public static ChatColor fromBukkit(String bukkit) {
        if (bukkit == null || bukkit.length() != 2 || bukkit.charAt(0) != '§') {
            return RESET;
        }
        return fromCode(bukkit.charAt(1));
    }
}

package org.nitrowater.waterapi.utils;

import org.nitrowater.waterapi.common.AnsiColor;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TextConverterUtil {
    private static final String ANSI_RESET = AnsiColor.RESET.code();
    private static final String ANSI_BOLD = AnsiColor.BOLD.code();
    private static final String ANSI_ITALIC = AnsiColor.ITALIC.code();
    private static final String ANSI_UNDERLINE = AnsiColor.UNDERLINE.code();
    private static final String ANSI_RED = AnsiColor.RED.code();
    private static final String ANSI_YELLOW = AnsiColor.YELLOW.code();
    private static final String ANSI_BLUE = AnsiColor.BLUE.code();
    private static final String ANSI_GREEN = AnsiColor.GREEN.code();
    private static final String ANSI_AQUA = AnsiColor.AQUA.code();
    private static final String ANSI_GRAY = AnsiColor.GRAY.code();
    private static final String ANSI_DARK_GRAY = AnsiColor.DARK_GRAY.code();
    // --- Line-level patterns ---
    private static final Pattern PATTERN_HR = Pattern.compile("^---+\\s*$");
    private static final Pattern PATTERN_ALERT = Pattern.compile("^>\\s*\\[!(\\w+)]\\s*(.*)");
    private static final Pattern PATTERN_QUOTE = Pattern.compile("^>\\s*(.*)");
    private static final Pattern PATTERN_H1 = Pattern.compile("^#\\s+(.*)");
    private static final Pattern PATTERN_H2 = Pattern.compile("^##\\s+(.*)");
    private static final Pattern PATTERN_H3 = Pattern.compile("^###\\s+(.*)");
    private static final Pattern PATTERN_H4_6 = Pattern.compile("^#{4,6}\\s+(.*)");
    private static final Pattern PATTERN_UL = Pattern.compile("^[-*]\\s+(.*)");
    private static final Pattern PATTERN_OL = Pattern.compile("^\\d+\\.\\s+(.*)");
    // --- Inline patterns ---
    private static final Pattern PATTERN_BOLD = Pattern.compile("\\*\\*(.+?)\\*\\*");
    private static final Pattern PATTERN_BOLD2 = Pattern.compile("__(.+?)__");
    private static final Pattern PATTERN_ITALIC = Pattern.compile("(?<!\\*)\\*(?!\\*)(.+?)(?<!\\*)\\*(?!\\*)");
    private static final Pattern PATTERN_ITALIC2 = Pattern.compile("(?<!_)_(?!_)(.+?)(?<!_)_(?!_)");
    private static final Pattern PATTERN_CODE = Pattern.compile("`(.*?)`");
    private static final Pattern PATTERN_LINK = Pattern.compile("\\[(.+?)]\\((.+?)\\)");
    // --- Strip patterns for plain text ---
    private static final Pattern STRIP_ALERT = Pattern.compile("(?m)^>\\s*\\[!\\w+]\\s*");
    private static final Pattern STRIP_QUOTE = Pattern.compile("(?m)^>\\s*");
    private static final Pattern STRIP_HEADER = Pattern.compile("(?m)^#{1,6}\\s+");
    private static final Pattern STRIP_BOLD = Pattern.compile("\\*\\*(.+?)\\*\\*");
    private static final Pattern STRIP_BOLD2 = Pattern.compile("__(.+?)__");
    private static final Pattern STRIP_ITALIC = Pattern.compile("\\*(.+?)\\*");
    private static final Pattern STRIP_ITALIC2 = Pattern.compile("_(.+?)_");
    private static final Pattern STRIP_CODE = Pattern.compile("`(.*?)`");
    private static final Pattern STRIP_LINK = Pattern.compile("\\[(.+?)\\]\\(.+?\\)");
    private static final Pattern STRIP_HR = Pattern.compile("(?m)^---+\\s*$");

    /**
     * Converts Markdown text to ANSI terminal friendly output.
     *
     * @param markdown The raw markdown string
     * @return Formatted string with ANSI escape codes
     */
    public static String toAnsi(String markdown) {
        if (markdown == null || markdown.isEmpty()) {
            return "";
        }
        String[] lines = markdown.split("\r?\n");
        StringBuilder result = new StringBuilder();

        for (String line : lines) {
            result.append(convertLineToAnsi(line)).append("\n");
        }
        // Remove trailing newline
        if (!result.isEmpty()) {
            result.setLength(result.length() - 1);
        }

        return result.toString();
    }

    /**
     * Converts Markdown text to plain text (strips all markdown syntax).
     *
     * @param markdown The raw markdown string
     * @return Plain text without any formatting markers
     */
    public static String toPlainText(String markdown) {
        if (markdown == null || markdown.isEmpty()) {
            return "";
        }

        String text = markdown;
        text = STRIP_ALERT.matcher(text).replaceAll("");
        text = STRIP_QUOTE.matcher(text).replaceAll("");
        text = STRIP_HEADER.matcher(text).replaceAll("");
        text = STRIP_BOLD.matcher(text).replaceAll("$1");
        text = STRIP_BOLD2.matcher(text).replaceAll("$1");
        text = STRIP_ITALIC.matcher(text).replaceAll("$1");
        text = STRIP_ITALIC2.matcher(text).replaceAll("$1");
        text = STRIP_CODE.matcher(text).replaceAll("$1");
        text = STRIP_LINK.matcher(text).replaceAll("$1");
        text = STRIP_HR.matcher(text).replaceAll("");
        return text.trim();
    }

    /**
     * Converts a single line of markdown to ANSI formatted output.
     */
    private static String convertLineToAnsi(String line) {
        if (StringUtil.isBlank(line)) return "";
        String trimmed = line.trim();
        // Horizontal rule
        Matcher mHr = PATTERN_HR.matcher(trimmed);
        if (mHr.matches()) {
            return ANSI_DARK_GRAY + "────────────────────────────" + ANSI_RESET;
        }
        // Blockquote with alert type: > [!IMPORTANT] content
        Matcher mAlert = PATTERN_ALERT.matcher(trimmed);
        if (mAlert.matches()) {
            String color = getAlertColor(mAlert.group(1));
            return color + "[" + mAlert.group(1) + "] " + ANSI_RESET + ANSI_BOLD + processInline(mAlert.group(2)) + ANSI_RESET;
        }
        // Regular blockquote: > content
        Matcher mQuote = PATTERN_QUOTE.matcher(trimmed);
        if (mQuote.matches()) {
            return ANSI_GRAY + "│ " + ANSI_RESET + processInline(mQuote.group(1));
        }
        // Header level 1: # content
        Matcher mH1 = PATTERN_H1.matcher(trimmed);
        if (mH1.matches()) {
            return ANSI_BOLD + ANSI_RED + processInline(mH1.group(1)) + ANSI_RESET;
        }
        // Header level 2: ## content
        Matcher mH2 = PATTERN_H2.matcher(trimmed);
        if (mH2.matches()) {
            return ANSI_BOLD + ANSI_YELLOW + processInline(mH2.group(1)) + ANSI_RESET;
        }
        // Header level 3: ### content
        Matcher mH3 = PATTERN_H3.matcher(trimmed);
        if (mH3.matches()) {
            return ANSI_BOLD + ANSI_GREEN + processInline(mH3.group(1)) + ANSI_RESET;
        }
        // Header level 4-6
        Matcher mH4 = PATTERN_H4_6.matcher(trimmed);
        if (mH4.matches()) {
            return ANSI_BOLD + ANSI_AQUA + processInline(mH4.group(1)) + ANSI_RESET;
        }
        // Unordered list: - content or * content
        Matcher mUl = PATTERN_UL.matcher(trimmed);
        if (mUl.matches()) {
            return "  " + ANSI_DARK_GRAY + "• " + ANSI_RESET + processInline(mUl.group(1));
        }
        // Ordered list: 1. content
        Matcher mOl = PATTERN_OL.matcher(trimmed);
        if (mOl.matches()) {
            String prefix = trimmed.replaceAll("^(\\d+\\.)\\s+.*", "$1");
            return "  " + ANSI_DARK_GRAY + prefix + " " + ANSI_RESET + processInline(mOl.group(1));
        }
        // Normal line with inline formatting
        return processInline(line);
    }

    /**
     * Processes inline markdown elements (bold, italic, code, links).
     */
    private static String processInline(String text) {
        if (text == null) {
            return "";
        }
        // Bold: **text** or __text__
        text = PATTERN_BOLD.matcher(text).replaceAll(ANSI_BOLD + "$1" + ANSI_RESET);
        text = PATTERN_BOLD2.matcher(text).replaceAll(ANSI_BOLD + "$1" + ANSI_RESET);
        // Italic: *text* or _text_
        text = PATTERN_ITALIC.matcher(text).replaceAll(ANSI_ITALIC + "$1" + ANSI_RESET);
        text = PATTERN_ITALIC2.matcher(text).replaceAll(ANSI_ITALIC + "$1" + ANSI_RESET);
        // Inline code: `code`
        text = PATTERN_CODE.matcher(text).replaceAll(ANSI_DARK_GRAY + "$1" + ANSI_RESET);
        // Links: [text](url) -> underlined text + gray url
        text = PATTERN_LINK.matcher(text).replaceAll(ANSI_UNDERLINE + "$1" + ANSI_RESET + " " + ANSI_DARK_GRAY + "($2)" + ANSI_RESET);
        return text;
    }
    /**
     * Gets the ANSI color for alert types like IMPORTANT, NOTE, WARNING, etc.
     */
    private static String getAlertColor(String alertType) {
        if (alertType == null) {
            return ANSI_GRAY;
        }
        return switch (alertType.toUpperCase()) {
            case "IMPORTANT", "WARNING", "CAUTION" -> ANSI_RED;
            case "NOTE", "TIP" -> ANSI_BLUE;
            default -> ANSI_YELLOW;
        };
    }
}

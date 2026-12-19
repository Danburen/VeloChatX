package org.nitrowater.waterapi.utils;

import org.nitrowater.waterapi.common.AnsiColor;
import org.nitrowater.waterapi.common.ChatColor;

import java.awt.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Colors {
    private static final Pattern PATTERN = Pattern.compile("§[0-9a-fA-Fr]");

    public static String getColorCode(ChatColor color) {
        return switch (color) {
            case BLACK -> "0";
            case DARK_BLUE -> "1";
            case DARK_GREEN -> "2";
            case DARK_AQUA -> "3";
            case DARK_RED -> "4";
            case DARK_PURPLE -> "5";
            case GOLD -> "6";
            case GRAY -> "7";
            case DARK_GRAY -> "8";
            case BLUE -> "9";
            case GREEN -> "a";
            case AQUA -> "b";
            case RED -> "c";
            case LIGHT_PURPLE -> "d";
            case YELLOW -> "e";
            case WHITE -> "f";
            case RESET -> "r";
            default -> "r"; // default reset color
        };
    }

    /**
     * Parses {@link Colors color-code} to show in the terminal.
     * Original text contains code §.
     *
     * @param origin   Original text
     * @return Parsed color text (with ANSI)
     */
    public static String parseColorToAnsi(String origin) {
        // Initializing StringBuilder for the final result
        StringBuilder sb = new StringBuilder();
        Matcher matcher = PATTERN.matcher(origin);
        int lastIndex = 0;
        // Process and replace color codes
        while (matcher.find()) {
            sb.append(origin, lastIndex, matcher.start());
            String colorCode = matcher.group();
            String ansiCode = ChatColor.fromBukkit(colorCode).ansiCode();
            sb.append(ansiCode);
            lastIndex = matcher.end();
        }
        // Append the remaining part of the original string
        sb.append(origin, lastIndex, origin.length());
        // Ensure the final string ends with RESET code if necessary
        String result = sb.toString();
        if (!result.endsWith(AnsiColor.RESET.code())) {
            result += AnsiColor.RESET;
        }
        return result;
    }
    //Only in minecraft use
    private static String getRainbowColor(int index, int length) {
        float hue = (index * 360.0f) / length; // hue
        // hue to rgb
        int rgb = Color.HSBtoRGB(hue / 360f, 1.0f, 1.0f);
        // generate the minecraft color code
        return String.format("§#%02x%02x%02x", (rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF);
    }

    public static String applyRainbow(String input) {
        StringBuilder rainbowText = new StringBuilder();
        int length = input.length();

        for (int i = 0; i < length; i++) {
            String color = getRainbowColor(i, length); // get the color of each char
            rainbowText.append(color).append(input.charAt(i)); // color the char
        }

        return rainbowText.toString();
    }

    public static String coloredText(String original,String colorCode){
        return "§"+ colorCode +original + "§r";
    }

    /**
     * Translate {@code &}-prefixed legacy color codes (e.g. {@code &a}, {@code &r}) into the
     * section-sign form understood by Minecraft and {@link MessageParser}.
     * <p>External sources such as LuckPerms prefixes/suffixes store their colors with
     * {@code &}, so they must be normalised before being parsed or converted.</p>
     *
     * @param message the text with optional {@code &} color codes
     * @return the text with {@code &} codes replaced by {@code §} codes; unchanged when
     *         {@code message} is {@code null} or contains no {@code &}
     */
    public static String translateAlternateColorCodes(String message) {
        if (message == null || message.indexOf('&') < 0) {
            return message;
        }
        StringBuilder translated = new StringBuilder(message.length());
        for (int i = 0; i < message.length(); i++) {
            char current = message.charAt(i);
            if (current == '&' && i + 1 < message.length() && isLegacyCode(message.charAt(i + 1))) {
                translated.append('§').append(Character.toLowerCase(message.charAt(i + 1)));
                i++;
            } else {
                translated.append(current);
            }
        }
        return translated.toString();
    }

    /** Whether {@code c} is a legacy color/format code ({@code 0-9a-fk-or}). */
    private static boolean isLegacyCode(char c) {
        char lower = Character.toLowerCase(c);
        return (lower >= '0' && lower <= '9')
                || (lower >= 'a' && lower <= 'f')
                || lower == 'k' || lower == 'l' || lower == 'm'
                || lower == 'n' || lower == 'o' || lower == 'r';
    }

    public static String coloredText(String original, ChatColor color){
        String colorCode = getColorCode(color);
        return coloredText(original, colorCode);
    }

    /**
     * Color the texts by split with codes
     * @param original original text
     * @param split split string
     * @param codes color codes to color text
     * @return colored text
     */
    public static String coloredText(String original, String split, ChatColor... codes){
        StringBuilder sb = new StringBuilder();
        String[] children = original.split(split);
        int n = children.length;
        for(int i = 0 ; i < n ; i++){
            sb.append(coloredText(children[i],codes[i % codes.length]));
            sb.append(split);
        }
        return sb.substring(0,sb.toString().length() - split.length());
    }

    /**
     * Remove all color codes and formatting (ANSI, Minecraft, and other common formats)
     *
     * @param input the input string that may contain color codes
     * @return cleaned string with all formatting codes removed
     */
    public static String stripAllColors(String input) {
        if (input == null) {
            return null;
        }
        // Remove all ANSI escape sequences (not just colors)
        String cleaned = input.replaceAll("\u001B\\[[;\\d]*[mK]", "");
        // Remove Minecraft color codes
        cleaned = cleaned.replaceAll("§[0-9a-fA-Fr]", "");
        // Remove HTML color tags (optional)
        cleaned = cleaned.replaceAll("<[^>]*color[^>]*>", "");
        return cleaned;
    }
}
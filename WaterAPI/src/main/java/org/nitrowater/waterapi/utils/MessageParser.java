package org.nitrowater.waterapi.utils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.ArrayList;
import java.util.List;

/**
 * Utility class for parsing Minecraft color codes into Adventure Components.
 * <p>
 * Supports:
 * <ul>
 *   <li>§0-§f: Colors (0=black, 1=dark_blue, ..., f=white)</li>
 *   <li>§r: Reset all styles</li>
 *   <li>§l: Bold</li>
 *   <li>§n: Underline</li>
 *   <li>§o: Italic</li>
 *   <li>§m: Strikethrough</li>
 * </ul>
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 */
public final class MessageParser {

    private MessageParser() {
        // Utility class
    }

    /**
     * Translate {@code &}-prefixed legacy color codes (e.g. {@code &a}, {@code &r}) into the
     * section-sign form understood by {@link #parse(String)}.
     * <p>External sources such as LuckPerms prefixes/suffixes store their colors with
     * {@code &}, so they must be normalised before being parsed or converted.</p>
     *
     * @param message the text with optional {@code &} color codes
     * @return the text with {@code &} codes replaced by {@code §} codes; unchanged when
     *         {@code message} is {@code null} or contains no {@code &}
     * @see Colors#translateAlternateColorCodes(String)
     */
    public static String translateAlternateColorCodes(String message) {
        return Colors.translateAlternateColorCodes(message);
    }

    /**
     * Parse a message with Minecraft color codes (§) into an Adventure Component.
     *
     * @param message the message with optional color codes
     * @return the parsed Component, or empty if message is null/empty
     */
    public static Component parse(String message) {
        if (message == null || message.isEmpty()) {
            return Component.empty();
        }

        List<Component> components = new ArrayList<>();
        StringBuilder currentText = new StringBuilder();
        TextColor currentColor = null;
        boolean bold = false;
        boolean italic = false;
        boolean underline = false;
        boolean strikethrough = false;

        for (int i = 0; i < message.length(); i++) {
            char c = message.charAt(i);
            // Check for § followed by a color/format code
            if (c == '§' && i + 1 < message.length()) {
                // Add current text segment with current style
                if (!currentText.isEmpty()) {
                    components.add(createStyledComponent(currentText.toString(), currentColor, bold, italic, underline, strikethrough));
                    currentText.setLength(0);
                }

                char code = Character.toLowerCase(message.charAt(i + 1));
                i++; // Skip the code character
                switch (code) {
                    case '0' -> currentColor = NamedTextColor.BLACK;
                    case '1' -> currentColor = NamedTextColor.DARK_BLUE;
                    case '2' -> currentColor = NamedTextColor.DARK_GREEN;
                    case '3' -> currentColor = NamedTextColor.DARK_AQUA;
                    case '4' -> currentColor = NamedTextColor.DARK_RED;
                    case '5' -> currentColor = NamedTextColor.DARK_PURPLE;
                    case '6' -> currentColor = NamedTextColor.GOLD;
                    case '7' -> currentColor = NamedTextColor.GRAY;
                    case '8' -> currentColor = NamedTextColor.DARK_GRAY;
                    case '9' -> currentColor = NamedTextColor.BLUE;
                    case 'a' -> currentColor = NamedTextColor.GREEN;
                    case 'b' -> currentColor = NamedTextColor.AQUA;
                    case 'c' -> currentColor = NamedTextColor.RED;
                    case 'd' -> currentColor = NamedTextColor.LIGHT_PURPLE;
                    case 'e' -> currentColor = NamedTextColor.YELLOW;
                    case 'f' -> currentColor = NamedTextColor.WHITE;
                    case 'r' -> {
                        // Reset all styles
                        currentColor = null;
                        bold = false;
                        italic = false;
                        underline = false;
                        strikethrough = false;
                    }
                    case 'l' -> bold = true;
                    case 'n' -> underline = true;
                    case 'o' -> italic = true;
                    case 'm' -> strikethrough = true;
                    default -> {
                        // Unknown code, treat as literal text
                        currentText.append('§').append(code);
                    }
                }
            } else {
                currentText.append(c);
            }
        }
        // Add the remaining text segment
        if (!currentText.isEmpty()) {
            components.add(createStyledComponent(currentText.toString(), currentColor, bold, italic, underline, strikethrough));
        }
        // Combine all components
        if (components.isEmpty()) {
            return Component.empty();
        } else if (components.size() == 1) {
            return components.get(0);
        } else {
            Component result = Component.empty();
            for (Component component : components) {
                result = result.append(component);
            }
            return result;
        }
    }

    /**
     * Create a styled Component with the given properties.
     *
     * @param text          the text content
     * @param color         the text color (null for default)
     * @param bold          whether to apply bold
     * @param italic        whether to apply italic
     * @param underline     whether to apply underline
     * @param strikethrough whether to apply strikethrough
     * @return the styled Component
     */
    private static Component createStyledComponent(String text, TextColor color, boolean bold, boolean italic, boolean underline, boolean strikethrough) {
        Style.Builder styleBuilder = Style.style();

        if (color != null) {
            styleBuilder.color(color);
        }

        if (bold) {
            styleBuilder.decoration(TextDecoration.BOLD, true);
        }
        if (italic) {
            styleBuilder.decoration(TextDecoration.ITALIC, true);
        }
        if (underline) {
            styleBuilder.decoration(TextDecoration.UNDERLINED, true);
        }
        if (strikethrough) {
            styleBuilder.decoration(TextDecoration.STRIKETHROUGH, true);
        }

        return Component.text(text, styleBuilder.build());
    }
}

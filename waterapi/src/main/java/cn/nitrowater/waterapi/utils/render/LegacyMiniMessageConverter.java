package cn.nitrowater.waterapi.utils.render;

import java.util.Locale;

/**
 * Converts legacy Minecraft color/format codes ({@code §} and {@code &}) into MiniMessage tags.
 * <p>
 * Used by the MiniMessage pipeline so templates can mix legacy codes with MiniMessage and
 * MiniPlaceholders tags. Only valid legacy codes are converted; non-code ampersands and
 * section signs are preserved as literal text.
 * </p>
 *
 * @since 3.0.0
 */
public final class LegacyMiniMessageConverter {

    private LegacyMiniMessageConverter() {
    }

    /**
     * Convert legacy color and formatting codes to MiniMessage tags.
     *
     * @param input raw text, may be {@code null}
     * @return converted text; {@code null} when the input is {@code null}
     */
    public static String toMiniMessage(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }
        StringBuilder output = new StringBuilder(input.length() + 16);
        int index = 0;
        while (index < input.length()) {
            char current = input.charAt(index);
            if (current == '§' || current == '&') {
                int consumed = convertCode(input, index, output);
                if (consumed > 0) {
                    index += consumed;
                    continue;
                }
            }
            output.append(current);
            index++;
        }
        return output.toString();
    }

    /**
     * Try to convert one legacy code at {@code index}.
     *
     * @return number of consumed characters, or {@code 0} when this is not a valid code
     */
    private static int convertCode(String input, int index, StringBuilder output) {
        if (index + 1 >= input.length()) {
            return 0;
        }
        char next = input.charAt(index + 1);

        // §#RRGGBB / &#RRGGBB
        if (next == '#') {
            if (index + 8 <= input.length()) {
                String hex = input.substring(index + 2, index + 8);
                if (isHex(hex)) {
                    output.append("<color:#").append(hex.toLowerCase(Locale.ROOT)).append('>');
                    return 8;
                }
            }
            return 0;
        }

        // §x§R§R§G§G§B§B / &x...
        if (Character.toLowerCase(next) == 'x') {
            if (index + 14 <= input.length()) {
                StringBuilder hex = new StringBuilder(6);
                int position = index + 2;
                boolean valid = true;
                for (int part = 0; part < 6; part++) {
                    char marker = input.charAt(position);
                    char digit = input.charAt(position + 1);
                    if ((marker != '§' && marker != '&') || Character.digit(digit, 16) < 0) {
                        valid = false;
                        break;
                    }
                    hex.append(digit);
                    position += 2;
                }
                if (valid) {
                    output.append("<color:#").append(hex.toString().toLowerCase(Locale.ROOT)).append('>');
                    return 14;
                }
            }
            return 0;
        }

        String tag = switch (Character.toLowerCase(next)) {
            case '0' -> "black";
            case '1' -> "dark_blue";
            case '2' -> "dark_green";
            case '3' -> "dark_aqua";
            case '4' -> "dark_red";
            case '5' -> "dark_purple";
            case '6' -> "gold";
            case '7' -> "gray";
            case '8' -> "dark_gray";
            case '9' -> "blue";
            case 'a' -> "green";
            case 'b' -> "aqua";
            case 'c' -> "red";
            case 'd' -> "light_purple";
            case 'e' -> "yellow";
            case 'f' -> "white";
            case 'k' -> "obfuscated";
            case 'l' -> "bold";
            case 'm' -> "strikethrough";
            case 'n' -> "underlined";
            case 'o' -> "italic";
            case 'r' -> "reset";
            default -> null;
        };
        if (tag == null) {
            return 0;
        }
        output.append('<').append(tag).append('>');
        return 2;
    }

    private static boolean isHex(String value) {
        if (value.length() != 6) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            if (Character.digit(value.charAt(i), 16) < 0) {
                return false;
            }
        }
        return true;
    }
}

package cn.nitrowater.velochatx.domain.player;

import java.time.Duration;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses and formats ban durations.
 * <p>
 * A bare number is interpreted as seconds ({@code 100} -> 100 seconds).
 * Compound values such as {@code 1d12h} are accepted; supported units are
 * {@code s} (seconds), {@code m} (minutes), {@code h} (hours), {@code d} (days),
 * {@code w} (weeks), {@code mo} (30-day months) and {@code y} (365-day years).
 * </p>
 */
public final class BanDuration {

    private static final Pattern PART = Pattern.compile("(\\d+)([a-zA-Z]*)");
    private static final long MAX_SECONDS = 100L * 365 * 24 * 60 * 60;

    private BanDuration() {
    }

    /**
     * Parse a duration expression.
     *
     * @param input duration text, e.g. {@code 100}, {@code 30m}, {@code 1d12h}
     * @return the parsed duration, always positive
     * @throws IllegalArgumentException when the input is blank, malformed, zero or too large
     */
    public static Duration parse(String input) {
        if (input == null) {
            throw new IllegalArgumentException("Duration is required");
        }
        String raw = input.trim();
        if (raw.isEmpty()) {
            throw new IllegalArgumentException("Duration is required");
        }

        Matcher matcher = PART.matcher(raw);
        long totalSeconds = 0L;
        int end = 0;
        boolean matched = false;
        while (matcher.find()) {
            if (matcher.start() != end) {
                throw invalid(raw);
            }
            matched = true;
            long amount;
            try {
                amount = Long.parseLong(matcher.group(1));
            } catch (NumberFormatException e) {
                throw invalid(raw);
            }
            if (amount <= 0L) {
                throw new IllegalArgumentException("Duration must be positive: " + raw);
            }
            long multiplier = multiplier(matcher.group(2), raw);
            try {
                totalSeconds = Math.addExact(totalSeconds, Math.multiplyExact(amount, multiplier));
            } catch (ArithmeticException e) {
                throw new IllegalArgumentException("Duration is too large: " + raw, e);
            }
            if (totalSeconds > MAX_SECONDS) {
                throw new IllegalArgumentException("Duration is too large: " + raw);
            }
            end = matcher.end();
        }
        if (!matched || end != raw.length()) {
            throw invalid(raw);
        }
        return Duration.ofSeconds(totalSeconds);
    }

    /**
     * Format a duration using the compact units accepted by {@link #parse(String)}.
     *
     * @param duration the duration to format
     * @return a compact representation such as {@code 1d 2h 3m 4s}
     */
    public static String format(Duration duration) {
        if (duration == null) {
            return "0s";
        }
        long totalSeconds = Math.max(0L, duration.getSeconds());
        if (totalSeconds == 0L && duration.getNano() > 0) {
            totalSeconds = 1L;
        }
        long days = totalSeconds / 86_400L;
        long hours = (totalSeconds % 86_400L) / 3_600L;
        long minutes = (totalSeconds % 3_600L) / 60L;
        long seconds = totalSeconds % 60L;

        StringBuilder builder = new StringBuilder();
        if (days > 0L) {
            builder.append(days).append("d ");
        }
        if (hours > 0L) {
            builder.append(hours).append("h ");
        }
        if (minutes > 0L) {
            builder.append(minutes).append("m ");
        }
        if (seconds > 0L || builder.isEmpty()) {
            builder.append(seconds).append('s');
        }
        return builder.toString().trim();
    }

    private static long multiplier(String rawUnit, String input) {
        return switch (rawUnit.toLowerCase(Locale.ROOT)) {
            case "", "s", "sec", "second", "seconds" -> 1L;
            case "m", "min", "minute", "minutes" -> 60L;
            case "h", "hour", "hours" -> 3_600L;
            case "d", "day", "days" -> 86_400L;
            case "w", "week", "weeks" -> 7L * 86_400L;
            case "mo", "month", "months" -> 30L * 86_400L;
            case "y", "year", "years" -> 365L * 86_400L;
            default -> throw invalid(input);
        };
    }

    private static IllegalArgumentException invalid(String input) {
        return new IllegalArgumentException("Invalid duration: " + input);
    }
}

package cn.nitrowater.velochatx.domain.player;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Unit tests for {@link BanDuration}: bare seconds, supported units, compound values,
 * formatting and invalid input handling.
 */
class BanDurationTest {

    @Test
    void bareNumberDefaultsToSeconds() {
        assertEquals(Duration.ofSeconds(100), BanDuration.parse("100"));
        assertEquals(Duration.ofSeconds(1), BanDuration.parse("1"));
    }

    @Test
    void supportsAllDocumentedUnits() {
        assertEquals(Duration.ofSeconds(30), BanDuration.parse("30s"));
        assertEquals(Duration.ofMinutes(15), BanDuration.parse("15m"));
        assertEquals(Duration.ofHours(2), BanDuration.parse("2h"));
        assertEquals(Duration.ofDays(3), BanDuration.parse("3d"));
        assertEquals(Duration.ofDays(14), BanDuration.parse("2w"));
        assertEquals(Duration.ofDays(60), BanDuration.parse("2mo"));
        assertEquals(Duration.ofDays(730), BanDuration.parse("2y"));
    }

    @Test
    void acceptsCompoundValuesAndCaseInsensitiveUnits() {
        assertEquals(Duration.parse("P1DT12H30M"),
                BanDuration.parse("1d12h30m"));
        assertEquals(Duration.ofMinutes(5), BanDuration.parse(" 5M "));
        assertEquals(Duration.ofMinutes(5), BanDuration.parse("5minutes"));
        assertEquals(Duration.ofHours(1), BanDuration.parse("1hour"));
    }

    @Test
    void formatUsesCompactUnits() {
        assertEquals("1s", BanDuration.format(Duration.ofSeconds(1)));
        assertEquals("2m 3s", BanDuration.format(Duration.ofSeconds(123)));
        assertEquals("1d 2h 3m 4s", BanDuration.format(
                Duration.ofDays(1).plusHours(2).plusMinutes(3).plusSeconds(4)));
        assertEquals("0s", BanDuration.format(Duration.ZERO));
    }

    @Test
    void rejectsBlankZeroInvalidAndOversizedValues() {
        assertThrows(IllegalArgumentException.class, () -> BanDuration.parse(null));
        assertThrows(IllegalArgumentException.class, () -> BanDuration.parse(""));
        assertThrows(IllegalArgumentException.class, () -> BanDuration.parse("   "));
        assertThrows(IllegalArgumentException.class, () -> BanDuration.parse("0"));
        assertThrows(IllegalArgumentException.class, () -> BanDuration.parse("-5"));
        assertThrows(IllegalArgumentException.class, () -> BanDuration.parse("5x"));
        assertThrows(IllegalArgumentException.class, () -> BanDuration.parse("1d 12h"));
        assertThrows(IllegalArgumentException.class, () -> BanDuration.parse("abc"));
        assertThrows(IllegalArgumentException.class, () -> BanDuration.parse("99999999999999999999"));
        assertThrows(IllegalArgumentException.class, () -> BanDuration.parse("1000y"));
    }
}

package org.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.utils.Colors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Guards the LuckPerms interoperability fix: prefixes/suffixes carry {@code &} color codes
 * and must be normalised before being parsed or converted.
 * <p>The helper lives in the Adventure-free {@link Colors} utility so it can be used and
 * tested without the Adventure runtime on the classpath.</p>
 */
class MessageParserColorTest {

    @Test
    void translatesAmpersandColorAndFormatCodes() {
        assertEquals("§a[Admin]§r Alice",
                Colors.translateAlternateColorCodes("&a[Admin]&r Alice"));
        assertEquals("§l§nBold", Colors.translateAlternateColorCodes("&L&NBold"));
        assertEquals("§8:§r", Colors.translateAlternateColorCodes("&8:&r"));
    }

    @Test
    void leavesNonCodeAmpersandsAndExistingColorsUntouched() {
        assertEquals("A & B", Colors.translateAlternateColorCodes("A & B"));
        assertEquals("&", Colors.translateAlternateColorCodes("&"));
        assertEquals("§calready", Colors.translateAlternateColorCodes("§calready"));
        assertNull(Colors.translateAlternateColorCodes(null));
        assertEquals("", Colors.translateAlternateColorCodes(""));
    }
}

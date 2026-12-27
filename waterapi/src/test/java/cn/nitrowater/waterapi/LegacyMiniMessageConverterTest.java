package cn.nitrowater.waterapi;

import cn.nitrowater.waterapi.utils.render.LegacyMiniMessageConverter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class LegacyMiniMessageConverterTest {

    @Test
    void convertsSectionAndAmpersandColorsAndFormats() {
        assertEquals("<green>Green <bold>Bold <reset>Normal",
                LegacyMiniMessageConverter.toMiniMessage("\u00A7aGreen \u00A7lBold \u00A7rNormal"));
        assertEquals("<red>Red <italic>Italic <underlined>Underline",
                LegacyMiniMessageConverter.toMiniMessage("&cRed &oItalic &nUnderline"));
        assertEquals("<obfuscated><strikethrough><dark_gray>x",
                LegacyMiniMessageConverter.toMiniMessage("&k&m&8x"));
    }

    @Test
    void convertsHexColorForms() {
        assertEquals("<color:#12abef>hex", LegacyMiniMessageConverter.toMiniMessage("\u00A7#12abEFhex"));
        assertEquals("<color:#12abef>hex", LegacyMiniMessageConverter.toMiniMessage("&#12abefhex"));
        assertEquals("<color:#123456>hex",
                LegacyMiniMessageConverter.toMiniMessage("\u00A7x\u00A71\u00A72\u00A73\u00A74\u00A75\u00A76hex"));
    }

    @Test
    void preservesLiteralTextAndMiniMessageTags() {
        assertEquals("A & B <gradient:red:blue>ok</gradient>",
                LegacyMiniMessageConverter.toMiniMessage("A & B <gradient:red:blue>ok</gradient>"));
        assertEquals("ends with \u00A7", LegacyMiniMessageConverter.toMiniMessage("ends with \u00A7"));
        assertEquals("bad \u00A7#12", LegacyMiniMessageConverter.toMiniMessage("bad \u00A7#12"));
        assertNull(LegacyMiniMessageConverter.toMiniMessage(null));
        assertEquals("", LegacyMiniMessageConverter.toMiniMessage(""));
    }
}

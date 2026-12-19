package org.nitrowater.waterapi.domain.banner;

import lombok.Getter;
import org.nitrowater.waterapi.common.AnsiColor;

@Getter
public enum BannerTheme {
    FOREST(    AnsiColor.GREEN,     AnsiColor.GRAY,   AnsiColor.WHITE,   AnsiColor.AQUA),
    OCEAN(     AnsiColor.AQUA,      AnsiColor.GRAY,   AnsiColor.WHITE,   AnsiColor.BLUE),
    SUNSET(    AnsiColor.RED,       AnsiColor.GRAY,   AnsiColor.WHITE,   AnsiColor.GOLD),
    GOLD(      AnsiColor.GOLD,      AnsiColor.GRAY,   AnsiColor.WHITE,   AnsiColor.YELLOW),
    CYBERPUNK( AnsiColor.LIGHT_PURPLE, AnsiColor.GRAY, AnsiColor.WHITE, AnsiColor.GREEN),
    DARK(      AnsiColor.DARK_GRAY, AnsiColor.GRAY,   AnsiColor.WHITE,   AnsiColor.GREEN),
    LIGHT(     AnsiColor.BLACK,     AnsiColor.DARK_GRAY, AnsiColor.BLACK, AnsiColor.DARK_BLUE);

    private final AnsiColor logo;      // ASCII art logo color
    private final AnsiColor key;       // "Application:" "Version:"
    private final AnsiColor value;     // normal
    private final AnsiColor accent;    // highlight (version, status)

    BannerTheme(AnsiColor logo, AnsiColor key, AnsiColor value, AnsiColor accent) {
        this.logo = logo;
        this.key = key;
        this.value = value;
        this.accent = accent;
    }
}

package org.nitrowater.waterapi.domain.shared.common;

/**
 * Platform-agnostic color enum for Minecraft.
 * <p>
 * Each platform adapter (Velocity, Bukkit, etc.) maps these to native color APIs.
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 */
public enum WColor {
    BLACK,
    DARK_BLUE,
    DARK_GREEN,
    DARK_AQUA,
    DARK_RED,
    DARK_PURPLE,
    GOLD,
    GRAY,
    DARK_GRAY,
    BLUE,
    GREEN,
    AQUA,
    RED,
    LIGHT_PURPLE,
    YELLOW,
    WHITE,
    RESET;

    // === Semantic aliases ===

    /** Warning color (yellow) */
    public static final WColor WARN = YELLOW;

    /** Error color (red) */
    public static final WColor ERROR = RED;

    /** Success color (green) */
    public static final WColor SUCCESS = GREEN;

    /** Info color (aqua) */
    public static final WColor INFO = AQUA;

    /** Highlight color (gold) */
    public static final WColor HIGHLIGHT = GOLD;
}

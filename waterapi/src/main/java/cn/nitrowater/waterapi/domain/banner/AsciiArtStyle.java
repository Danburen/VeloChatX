package cn.nitrowater.waterapi.domain.banner;

/**
 * Legacy ASCII art style used by {@link cn.nitrowater.waterapi.utils.AsciiArtLineGenerator}.
 *
 * @deprecated Prefer declaring a {@code banner.txt} in resources with Spring Boot-style placeholders
 *             (for example {@code }) instead of generating ASCII art in code.
 */
@Deprecated(since = "2.1.1", forRemoval = false)
public enum AsciiArtStyle {
    BASIC,;
}

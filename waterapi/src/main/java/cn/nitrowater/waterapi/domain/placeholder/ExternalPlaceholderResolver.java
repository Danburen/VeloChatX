package cn.nitrowater.waterapi.domain.placeholder;

import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

/**
 * Optional bridge for placeholders owned by external plugins (for example MiniPlaceholders).
 * <p>
 * Implementations live in the platform plugin module so WaterAPI itself never requires the
 * external library at runtime. When no provider is installed the renderer simply skips this
 * resolver and normal MiniMessage/legacy rendering continues.
 * </p>
 *
 * @since 3.0.0
 */
public interface ExternalPlaceholderResolver {

    /**
     * Whether the external placeholder provider is currently available.
     *
     * @return {@code true} when placeholders can be resolved
     */
    boolean isAvailable();

    /**
     * Build a tag resolver for the given audience.
     *
     * @param audience native platform audience (for example a Velocity {@code Player}), or
     *                 {@code null} for global-only context
     * @return a resolver that never returns {@code null}
     */
    TagResolver resolve(Object audience);
}

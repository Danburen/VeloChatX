package cn.nitrowater.waterapi.hock;

import cn.nitrowater.waterapi.domain.placeholder.ExternalPlaceholderResolver;
import io.github.miniplaceholders.api.MiniPlaceholders;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

/**
 * MiniPlaceholders implementation of {@link ExternalPlaceholderResolver}.
 * <p>Instantiated only after both the plugin presence check and API class lookup succeed.</p>
 *
 * @since 3.0.0
 */
final class MiniPlaceholdersResolver implements ExternalPlaceholderResolver {

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public TagResolver resolve(Object audience) {
        if (audience instanceof Audience) {
            return MiniPlaceholders.audienceGlobalPlaceholders();
        }
        return MiniPlaceholders.globalPlaceholders();
    }
}

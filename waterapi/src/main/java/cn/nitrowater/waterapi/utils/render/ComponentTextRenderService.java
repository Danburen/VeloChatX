package cn.nitrowater.waterapi.utils.render;

import cn.nitrowater.waterapi.domain.placeholder.ExternalPlaceholderResolver;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholderService;
import cn.nitrowater.waterapi.domain.shared.common.ChatFormatModel;
import cn.nitrowater.waterapi.utils.Colors;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.ArrayList;
import java.util.List;

/**
 * Component text render service used on Velocity.
 * <p>
 * Pipeline: internal placeholders -> format model parsing. Legacy models parse section/ampersand
 * codes into an Adventure component. {@code mini-message} converts legacy color codes to
 * MiniMessage tags, applies optional external tag resolvers (for example MiniPlaceholders), and
 * falls back to legacy parsing when MiniMessage rejects the input.
 * </p>
 *
 * @since 3.0.0
 */
public final class ComponentTextRenderService implements TextRenderService<Component> {

    private static final LegacyComponentSerializer LEGACY_SERIALIZER =
            LegacyComponentSerializer.legacySection();
    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

    private final PlaceholderService placeholderService;
    private final List<ExternalPlaceholderResolver> externalResolvers;
    private volatile ChatFormatModel model = ChatFormatModel.NONE;

    /**
     * Create a component render service.
     *
     * @param placeholderService  optional internal placeholder service
     * @param externalResolvers   optional parse-time resolver providers
     */
    public ComponentTextRenderService(PlaceholderService placeholderService,
                                      ExternalPlaceholderResolver... externalResolvers) {
        this.placeholderService = placeholderService;
        List<ExternalPlaceholderResolver> resolvers = new ArrayList<>();
        if (externalResolvers != null) {
            for (ExternalPlaceholderResolver resolver : externalResolvers) {
                if (resolver != null) {
                    resolvers.add(resolver);
                }
            }
        }
        this.externalResolvers = List.copyOf(resolvers);
    }

    @Override
    public ChatFormatModel getModel() {
        return model;
    }

    @Override
    public void setModel(ChatFormatModel model) {
        this.model = model == null ? ChatFormatModel.NONE : model;
    }

    @Override
    public Component render(TextRenderRequest request) {
        if (request == null || request.text() == null) {
            return null;
        }
        String text = resolvePlaceholders(request.text(), request);
        ChatFormatModel effectiveModel = request.model() == null ? model : request.model();
        if (effectiveModel == ChatFormatModel.MINI_MESSAGE) {
            try {
                return parseMiniMessage(LegacyMiniMessageConverter.toMiniMessage(text), request);
            } catch (RuntimeException ignored) {
                // Malformed MiniMessage input: fall back to the text before tag conversion.
            }
        }
        return parseLegacy(text);
    }

    /**
     * Parse legacy section/ampersand color codes into a component.
     *
     * @param text legacy text
     * @return parsed component, never {@code null}
     */
    public static Component parseLegacy(String text) {
        if (text == null || text.isEmpty()) {
            return Component.empty();
        }
        return LEGACY_SERIALIZER.deserialize(Colors.translateAlternateColorCodes(text));
    }

    private String resolvePlaceholders(String text, TextRenderRequest request) {
        if (placeholderService == null
                || (request.placeholderContext() == null && request.args().isEmpty())) {
            return text;
        }
        String resolved = placeholderService.resolve(text, request.placeholderContext(), request.args());
        return resolved == null ? "" : resolved;
    }

    private Component parseMiniMessage(String text, TextRenderRequest request) {
        if (text == null || text.isEmpty()) {
            return Component.empty();
        }
        Object audience = nativeAudience(request);
        TagResolver resolver = resolveTags(audience);
        if (audience instanceof Audience adventureAudience) {
            return MINI_MESSAGE.deserialize(text, adventureAudience, resolver);
        }
        return MINI_MESSAGE.deserialize(text, resolver);
    }

    private static Object nativeAudience(TextRenderRequest request) {
        if (request.nativeAudience() != null) {
            return request.nativeAudience();
        }
        return request.audience() == null ? null : request.audience().toNative();
    }

    private TagResolver resolveTags(Object audience) {
        if (externalResolvers.isEmpty()) {
            return TagResolver.empty();
        }
        List<TagResolver> resolvers = new ArrayList<>();
        for (ExternalPlaceholderResolver external : externalResolvers) {
            if (!external.isAvailable()) {
                continue;
            }
            TagResolver resolver = external.resolve(audience);
            if (resolver != null) {
                resolvers.add(resolver);
            }
        }
        if (resolvers.isEmpty()) {
            return TagResolver.empty();
        }
        return resolvers.size() == 1 ? resolvers.get(0) : TagResolver.resolver(resolvers);
    }
}

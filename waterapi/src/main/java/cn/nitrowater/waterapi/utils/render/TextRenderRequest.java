package cn.nitrowater.waterapi.utils.render;

import cn.nitrowater.waterapi.domain.placeholder.PlaceholderContext;
import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.shared.common.ChatFormatModel;

import java.util.Map;

/**
 * Immutable request passed to a {@link TextRenderService}.
 * <p>
 * Placeholder resolution happens inside rendering when a
 * {@link PlaceholderContext} or dynamic arguments are supplied. The optional native audience is
 * used for parse-time placeholder providers such as MiniPlaceholders without exposing Adventure
 * types in the shared API.
 * </p>
 *
 * @since 3.0.0
 */
public record TextRenderRequest(
        String text,
        UPlayer audience,
        Object nativeAudience,
        PlaceholderContext placeholderContext,
        Map<String, String> args,
        ChatFormatModel model
) {

    public TextRenderRequest {
        args = args == null ? Map.of() : args;
    }

    public static TextRenderRequest of(String text) {
        return new TextRenderRequest(text, null, null, null, Map.of(), null);
    }

    public static TextRenderRequest of(String text, UPlayer audience) {
        return new TextRenderRequest(text, audience, null, null, Map.of(), null);
    }

    public static TextRenderRequest of(String text, UPlayer audience, ChatFormatModel model) {
        return new TextRenderRequest(text, audience, null, null, Map.of(), model);
    }

    public static TextRenderRequest of(String text, UPlayer audience,
                                       PlaceholderContext placeholderContext,
                                       Map<String, String> args) {
        return new TextRenderRequest(text, audience, null, placeholderContext, args, null);
    }

    public static TextRenderRequest of(String text, UPlayer audience,
                                       PlaceholderContext placeholderContext,
                                       Map<String, String> args, ChatFormatModel model) {
        return new TextRenderRequest(text, audience, null, placeholderContext, args, model);
    }

    public static TextRenderRequest withNativeAudience(String text, Object nativeAudience) {
        return new TextRenderRequest(text, null, nativeAudience, null, Map.of(), null);
    }
}

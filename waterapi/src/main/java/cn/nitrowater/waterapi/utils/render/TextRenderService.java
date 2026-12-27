package cn.nitrowater.waterapi.utils.render;

import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.shared.common.ChatFormatModel;

/**
 * Platform-aware text rendering service.
 * <p>
 * Implementations own the platform output type: Adventure {@code Component} on Velocity,
 * legacy {@code String} on BungeeCord. The interface itself has no Adventure dependency so
 * legacy platforms can load it without Adventure on the classpath.
 * </p>
 *
 * @param <T> rendered output type
 * @since 3.0.0
 */
public interface TextRenderService<T> {

    ChatFormatModel getModel();

    void setModel(ChatFormatModel model);

    /**
     * Render a request using the configured or explicitly requested format model.
     *
     * @param request render request
     * @return rendered platform object, or {@code null} when the request or its text is {@code null}
     */
    T render(TextRenderRequest request);

    default T render(String text) {
        return render(TextRenderRequest.of(text));
    }

    default T render(String text, UPlayer audience) {
        return render(TextRenderRequest.of(text, audience));
    }

    /**
     * Default legacy string service for tests and platforms without component output.
     *
     * @return legacy string renderer
     */
    static TextRenderService<String> legacy() {
        return new LegacyTextRenderService(null);
    }
}

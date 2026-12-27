package cn.nitrowater.waterapi.utils.render;

import cn.nitrowater.waterapi.domain.placeholder.PlaceholderService;
import cn.nitrowater.waterapi.domain.shared.common.ChatFormatModel;
import cn.nitrowater.waterapi.utils.Colors;

/**
 * Legacy string text render service used on BungeeCord.
 * <p>
 * Always resolves internal placeholders (when a context or args are supplied) and normalizes
 * legacy color codes to section-sign form. Component-only format models are ignored here.
 * </p>
 *
 * @since 3.0.0
 */
public final class LegacyTextRenderService implements TextRenderService<String> {

    private final PlaceholderService placeholderService;
    private volatile ChatFormatModel model = ChatFormatModel.NONE;

    /**
     * Create a legacy string render service.
     *
     * @param placeholderService optional internal placeholder service
     */
    public LegacyTextRenderService(PlaceholderService placeholderService) {
        this.placeholderService = placeholderService;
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
    public String render(TextRenderRequest request) {
        if (request == null || request.text() == null) {
            return null;
        }
        String text = request.text();
        if (placeholderService != null
                && (request.placeholderContext() != null || !request.args().isEmpty())) {
            String resolved = placeholderService.resolve(
                    text, request.placeholderContext(), request.args());
            text = resolved == null ? "" : resolved;
        }
        return Colors.translateAlternateColorCodes(text);
    }
}

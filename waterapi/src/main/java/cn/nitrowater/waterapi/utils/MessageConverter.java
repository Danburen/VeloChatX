package cn.nitrowater.waterapi.utils;

import cn.nitrowater.waterapi.domain.shared.common.ChatFormatModel;
import cn.nitrowater.waterapi.utils.render.ComponentTextRenderService;
import cn.nitrowater.waterapi.utils.render.TextRenderRequest;
import net.kyori.adventure.text.Component;

public final class MessageConverter {

    private static final ComponentTextRenderService RENDERER =
            new ComponentTextRenderService(null);

    public static Component convert(ChatFormatModel formatMode, String message) {
        ChatFormatModel effective = formatMode == null ? ChatFormatModel.NONE : formatMode;
        Component rendered = RENDERER.render(TextRenderRequest.of(message, null, effective));
        return rendered == null ? Component.empty() : rendered;
    }
}

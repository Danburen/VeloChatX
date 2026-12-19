package org.nitrowater.waterapi.utils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.nitrowater.waterapi.domain.shared.common.ChatFormatModel;

public final class MessageConverter {
    private static final LegacyComponentSerializer LEGACY_SERIALIZER =
            LegacyComponentSerializer.legacySection();
    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

    public static Component convert(ChatFormatModel formatMode, String message) {
        return switch (formatMode) {
            case NONE -> Component.text(message);  // raw
            case LEGACY -> LEGACY_SERIALIZER.deserialize(message);  // parse code of §
            case MINI_MESSAGE -> MINI_MESSAGE.deserialize(message); // parse code of <>
        };
    }
}

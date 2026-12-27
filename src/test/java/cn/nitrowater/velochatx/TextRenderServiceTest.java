package cn.nitrowater.velochatx;

import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.placeholder.ExternalPlaceholderResolver;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholderContext;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholderServiceImpl;
import cn.nitrowater.waterapi.domain.shared.common.ChatFormatModel;
import cn.nitrowater.waterapi.utils.render.ComponentTextRenderService;
import cn.nitrowater.waterapi.utils.render.TextRenderRequest;
import cn.nitrowater.waterapi.utils.render.TextRenderService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextRenderServiceTest {

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    private static String legacy(Component component) {
        return LegacyComponentSerializer.legacySection().serialize(component);
    }

    private static TextRenderService<Component> componentService(
            PlaceholderServiceImpl placeholders, ExternalPlaceholderResolver... resolvers) {
        return new ComponentTextRenderService(placeholders, resolvers);
    }

    @Test
    void legacyModeParsesSectionAndAmpersandCodesIntoComponent() {
        TextRenderService<Component> service = componentService(null);
        service.setModel(ChatFormatModel.LEGACY);

        Component component = service.render("\u00A7aGreen &lBold", null);

        assertEquals("Green Bold", plain(component));
        assertTrue(legacy(component).contains("\u00A7"));
    }

    @Test
    void miniMessageModeAcceptsLegacyCodesAlongsideMiniMessageTags() {
        TextRenderService<Component> service = componentService(null);
        service.setModel(ChatFormatModel.MINI_MESSAGE);

        Component component = service.render("\u00A7cRed <bold>Bold</bold> &aGreen", null);

        assertEquals("Red Bold Green", plain(component));
        assertTrue(legacy(component).contains("\u00A7"));
    }

    @Test
    void internalPlaceholdersResolveBeforeColorConversion() {
        PlaceholderServiceImpl placeholders = new PlaceholderServiceImpl();
        placeholders.register("name", context -> "&aAlice");
        TextRenderService<Component> service = componentService(placeholders);
        service.setModel(ChatFormatModel.MINI_MESSAGE);

        Component component = service.render(TextRenderRequest.of(
                "Hello {Name}", null, PlaceholderContext.builder().build(), null));

        assertEquals("Hello Alice", plain(component));
        assertTrue(legacy(component).contains("\u00A7"));
    }

    @Test
    void externalPlaceholderResolverIsInvokedInMiniMessageMode() {
        ExternalPlaceholderResolver resolver = new ExternalPlaceholderResolver() {
            @Override
            public boolean isAvailable() {
                return true;
            }

            @Override
            public TagResolver resolve(Object audience) {
                return TagResolver.resolver("ext_name",
                        Tag.selfClosingInserting(Component.text("Alice")));
            }
        };
        TextRenderService<Component> service = componentService(null, resolver);
        service.setModel(ChatFormatModel.MINI_MESSAGE);

        Component component = service.render("Hello <ext_name> &a!", null);

        assertEquals("Hello Alice !", plain(component));
    }

    @Test
    void absentExternalResolverLeavesTagsUntouchedAndFallsBackSafely() {
        TextRenderService<Component> service = componentService(null);
        service.setModel(ChatFormatModel.MINI_MESSAGE);

        Component component = service.render("Hello <ext_name>", null);

        assertEquals("Hello <ext_name>", plain(component));
    }

    @Test
    void legacyServiceReturnsTranslatedStringsAndComponentServiceReturnsComponents() {
        TextRenderService<String> legacyService = TextRenderService.legacy();
        assertEquals("\u00A7aHello", legacyService.render("&aHello", (UPlayer) null));

        TextRenderService<Component> componentService = componentService(null);
        componentService.setModel(ChatFormatModel.MINI_MESSAGE);
        Component rendered = componentService.render("\u00A7bHi <bold>there</bold>", null);
        assertInstanceOf(Component.class, rendered);
        assertEquals("Hi there", plain(rendered));
    }
}

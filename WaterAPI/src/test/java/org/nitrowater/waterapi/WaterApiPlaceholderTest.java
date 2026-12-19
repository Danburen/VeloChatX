package org.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.domain.placeholder.PlaceholderContext;
import org.nitrowater.waterapi.domain.placeholder.PlaceholderServiceImpl;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Placeholder resolution behaviour: contributor registration, case-insensitive keys,
 * literal-text preservation and pattern-based dynamic placeholders.
 */
class WaterApiPlaceholderTest {

    @Test
    void contributorPlaceholdersAndDynamicPatternResolve() {
        PlaceholderServiceImpl service = new PlaceholderServiceImpl();
        service.registerContributor(svc -> {
            svc.register("server", ctx -> "Lobby");
            svc.register("player", ctx -> "Steve");
            svc.register("online", ctx -> "7");
            // Mirrors ChannelServiceImpl: "{login_channel_online}" -> "login"
            svc.registerDynamic("channel_online", (fullKey, ctx) ->
                    fullKey.replace("_channel_online", "") + "=42");
        });

        // static placeholders: case-insensitive keys, literal text keeps its casing
        assertEquals("Lobby/Steve/7 says Hi",
                service.resolve("{server}/{Player}/{ONLINE} says Hi", PlaceholderContext.ofServer("lobby")));

        // dynamic pattern placeholder, mixed case
        assertEquals("login=42",
                service.resolve("{Login_Channel_Online}", PlaceholderContext.ofServer("lobby")));
    }

    @Test
    void unknownPlaceholderIsLeftUntouched() {
        PlaceholderServiceImpl service = new PlaceholderServiceImpl();
        assertEquals("no {unknown} here",
                service.resolve("no {unknown} here", PlaceholderContext.ofServer("lobby")));
    }

    @Test
    void argsAreAppliedOnlyForPresentPlaceholders() {
        PlaceholderServiceImpl service = new PlaceholderServiceImpl();
        // {player} has no resolver -> stays literal; {message} is supplied via args
        assertEquals("{player}: hello",
                service.resolve("{player}: {message}",
                        PlaceholderContext.ofServer("lobby"),
                        java.util.Map.of("message", "hello")));
    }

    @Test
    void contextDynamicParamsResolveWhenNoExplicitArgs() {
        PlaceholderServiceImpl service = new PlaceholderServiceImpl();
        // Mirrors the ban-words log line: the chat message travels in the context, not as an
        // explicit arg, and must still replace {Message}.
        PlaceholderContext context = PlaceholderContext.builder()
                .dynamicParams(java.util.Map.of("message", "hi there"))
                .build();
        assertEquals("hi there", service.resolve("{Message}", context));
    }

    @Test
    void explicitArgsTakePrecedenceOverContextDynamicParams() {
        PlaceholderServiceImpl service = new PlaceholderServiceImpl();
        PlaceholderContext context = PlaceholderContext.builder()
                .dynamicParams(java.util.Map.of("message", "from-context"))
                .build();
        assertEquals("from-args",
                service.resolve("{message}", context, java.util.Map.of("message", "from-args")));
    }
}

package org.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.domain.config.application.SourceType;
import org.nitrowater.waterapi.domain.kernel.ConfigLoader;
import org.nitrowater.waterapi.domain.kernel.KernelEventHandler;
import org.nitrowater.waterapi.domain.kernel.LocaleConfig;
import org.nitrowater.waterapi.domain.logger.JavaLoggerServiceImpl;
import org.nitrowater.waterapi.domain.message.MessageServiceImpl;
import org.nitrowater.waterapi.domain.shared.config.ConfigData;
import org.nitrowater.waterapi.domain.shared.config.FileConfigData;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Regression guard for the {@code getMessage(key, lang)} contract: the implementation used to
 * read its two {@code String} parameters in the opposite order, so every explicit-locale lookup
 * missed and rendered {@code MESSAGE_MISSING<...>}.
 */
class MessageServiceImplLocaleTest {

    private static ConfigData data(Map<String, Object> values) {
        return new FileConfigData(new HashMap<>(values));
    }

    @Test
    void explicitLocaleLookupUsesKeyThenLanguage() {
        // ConfigLoader receives resource paths without an extension (PathUtil.buildResourcePath).
        Map<String, ConfigData> resources = new HashMap<>();
        resources.put("message/zh", data(Map.of("ban-words-message", "不要发违规词")));
        resources.put("message/en", data(Map.of("ban-words-message", "No banned words")));
        resources.put("system-message/zh", data(Map.of()));
        resources.put("system-message/en", data(Map.of()));

        ConfigLoader loader = new StubConfigLoader(
                data(Map.of("ban-words-message", "DEFAULT banned")), resources);
        MessageServiceImpl service = new MessageServiceImpl(
                new JavaLoggerServiceImpl("vcx-test"),
                new LocaleConfig("zh", List.of("en")),
                loader,
                new NoopEventHandler());

        assertEquals("不要发违规词", service.getMessage("ban-words-message", "zh"));
        assertEquals("No banned words", service.getMessage("ban-words-message", "en"));
        assertEquals("DEFAULT banned", service.getMessage("ban-words-message"));
    }

    private record StubConfigLoader(ConfigData defaultData, Map<String, ConfigData> resources)
            implements ConfigLoader {

        @Override
        public ConfigData load(ConfigData origin, String baseName, SourceType sourceType) {
            return resource(baseName);
        }

        @Override
        public ConfigData load(String baseName, SourceType sourceType) {
            return resource(baseName);
        }

        @Override
        public ConfigData load(String baseName, SourceType sourceType, Locale locale) {
            return resource(baseName);
        }

        @Override
        public ConfigData loadAll(SourceType sourceType, String... baseNames) {
            return defaultData;
        }

        @Override
        public ConfigData loadOrCreate(String baseName, List<String> languageChain) {
            return defaultData;
        }

        private ConfigData resource(String path) {
            return resources.getOrDefault(path, data(Map.of()));
        }
    }

    private static final class NoopEventHandler implements KernelEventHandler {
        @Override
        public void handlePluginError() {
        }

        @Override
        public void skipPlayerMessageLoad() {
        }

        @Override
        public void handleKernelConfigUpdate() {
        }
    }
}

package org.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.domain.config.application.ConfigService;
import org.nitrowater.waterapi.domain.infra.io.file.FileExtension;
import org.nitrowater.waterapi.domain.shared.config.ConfigData;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Contract of {@link ConfigService#getConfigExtension()} /
 * {@link ConfigService#isSelfUpdatable()}: the self-update machinery locates the on-disk file and
 * the shipped default from the declared extension, and only YAML files are safely mergeable, so
 * non-YAML configs opt out of self-update by default.
 */
class ConfigExtensionContractTest {

    /** Service that takes the {@link ConfigService} defaults (extension = YAML). */
    private static ConfigService defaultService() {
        return new ConfigService() {
            @Override
            public ConfigData getConfigData() {
                return null;
            }

            @Override
            public String getConfigBaseName() {
                return "demo";
            }

            @Override
            public void reload() {
            }
        };
    }

    private static ConfigService service(FileExtension extension) {
        return new ConfigService() {
            @Override
            public ConfigData getConfigData() {
                return null;
            }

            @Override
            public String getConfigBaseName() {
                return "demo";
            }

            @Override
            public FileExtension getConfigExtension() {
                return extension;
            }

            @Override
            public void reload() {
            }
        };
    }

    @Test
    void configExtensionDefaultsToYaml() {
        ConfigService defaults = defaultService();
        assertEquals(FileExtension.YML, defaults.getConfigExtension());
        assertTrue(defaults.isSelfUpdatable(), "YAML configs are self-updatable");
    }

    @Test
    void nonYamlFormatsAreExcludedFromSelfUpdate() {
        assertFalse(service(FileExtension.PROPERTIES).isSelfUpdatable(),
                "non-YAML formats are not supported by the YAML merge, so they must not self-update");
    }
}

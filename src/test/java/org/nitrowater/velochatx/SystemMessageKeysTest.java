package org.nitrowater.velochatx;

import org.junit.jupiter.api.Test;
import org.nitrowater.velochatx.domain.shared.VeloChatXSystemMessage;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards that every {@link VeloChatXSystemMessage} key actually exists in both shipped
 * {@code system-message/*.yml} templates (the counterpart of {@link ConfigKeysTest} for
 * {@code ConfigKey}), and that no orphan key lingers in the templates after a dead enum
 * constant is removed.
 */
class SystemMessageKeysTest {

    @Test
    void everySystemMessageKeyExistsInBothLanguages() throws Exception {
        for (String lang : new String[]{"en", "zh"}) {
            Map<String, Object> yml = loadYaml("system-message/" + lang + ".yml");
            for (VeloChatXSystemMessage message : VeloChatXSystemMessage.values()) {
                assertTrue(yml.containsKey(message.getKey()),
                        "missing system-message key '" + message.getKey() + "' in "
                                + lang + ".yml");
            }
        }
    }

    /**
     * The first-launch guide links are locale-owned text, not per-language enum keys: one key
     * carries both doc sites, with a real line break between them.
     */
    @Test
    void firstLaunchDocsIsOneLocaleOwnedMessageWithBothLinks() throws Exception {
        for (String lang : new String[]{"en", "zh"}) {
            Map<String, Object> yml = loadYaml("system-message/" + lang + ".yml");
            String docs = (String) yml.get(VeloChatXSystemMessage.FIRST_LAUNCH_DOCS.getKey());
            assertNotNull(docs, lang + ".yml must localize first-launch-docs");
            assertTrue(docs.contains("https://danburen.github.io/nitrowater-plugin-docs/velochatx/en/"),
                    lang + " first-launch-docs lost the international link");
            assertTrue(docs.contains("https://docs.nitrowater.cn/plugin/velochatx/"),
                    lang + " first-launch-docs lost the China link");
            assertTrue(docs.contains("\n"),
                    lang + " first-launch-docs must keep the two links on separate lines");
        }
    }

    /** Reverse check: every non-bookkeeping yml key must still have a live enum constant. */
    @Test
    void noOrphanSystemMessageKeysInTemplates() throws Exception {
        Set<String> liveKeys = new HashSet<>();
        for (VeloChatXSystemMessage message : VeloChatXSystemMessage.values()) {
            liveKeys.add(message.getKey());
        }
        for (String lang : new String[]{"en", "zh"}) {
            Map<String, Object> yml = loadYaml("system-message/" + lang + ".yml");
            for (String key : yml.keySet()) {
                if ("config-version".equals(key)) {
                    continue;
                }
                assertTrue(liveKeys.contains(key),
                        "orphan system-message key '" + key + "' in " + lang
                                + ".yml has no VeloChatXSystemMessage constant");
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> loadYaml(String resource) throws Exception {
        try (InputStream is = SystemMessageKeysTest.class.getClassLoader().getResourceAsStream(resource)) {
            assertNotNull(is, resource + " must be on the classpath");
            return new Yaml().load(is);
        }
    }
}

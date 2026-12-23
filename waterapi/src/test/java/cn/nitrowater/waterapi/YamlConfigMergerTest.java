package cn.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import cn.nitrowater.waterapi.domain.shared.config.YamlConfigParser;
import cn.nitrowater.waterapi.utils.diff.YamlConfigMerger;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression tests for the comment-preserving config self-update merge.
 */
class YamlConfigMergerTest {

    private static final YamlConfigParser PARSER = new YamlConfigParser();

    private static Map<String, Object> parse(String text) throws Exception {
        return PARSER.parse(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void supplementsMissingOverwritesChangedKeepsUserOnlyAndComments() throws Exception {
        String shipped = String.join("\n",
                "# shipped header",
                "config-version: 2.0.2",
                "tab-list:",
                "  enable: true",
                "  refresh-ratio: 0.5   # ratio",
                "  interval: 1000"
        );
        String user = String.join("\n",
                "# my header",
                "config-version: 2.0.2",
                "tab-list:",
                "  enable: true",
                "  interval: 2000   # mine",
                "  my-extra: hello"
        );

        List<String> merged = YamlConfigMerger.merge(
                Arrays.asList(user.split("\n", -1)),
                Arrays.asList(shipped.split("\n", -1)),
                parse(user),
                parse(shipped),
                List.of("# updated")
        );
        String result = String.join("\n", merged);

        assertTrue(result.startsWith("# updated"), "update header must be prepended");
        assertTrue(result.contains("# my header"), "user's own comment must be preserved");
        assertTrue(result.contains("refresh-ratio: 0.5"), "missing key must be added");
        assertTrue(result.contains("# ratio"), "shipped comment of the missing key must be carried over");
        assertTrue(result.contains("interval: 2000"), "changed value must be KEPT (user-owned)");
        assertFalse(result.contains("interval: 1000"), "changed value must NOT be overwritten");
        assertTrue(result.contains("my-extra: hello"), "user-only key must be kept");
    }

    @Test
    void configVersionAlwaysTracksShippedValue() throws Exception {
        String shipped = "config-version: 2.0.3\nenable: true";
        String user = "config-version: 2.0.2\nenable: true";

        List<String> merged = YamlConfigMerger.merge(
                Arrays.asList(user.split("\n", -1)),
                Arrays.asList(shipped.split("\n", -1)),
                parse(user),
                parse(shipped),
                List.of()
        );
        String result = String.join("\n", merged);

        assertTrue(result.contains("config-version: 2.0.3"), "config-version must be synced to the shipped value");
        assertFalse(result.contains("config-version: 2.0.2"));
    }

    @Test
    void missingInlineCommentIsSupplemented() throws Exception {
        String shipped = "enable: true   # whether enabled";
        String user = "enable: true";

        List<String> merged = YamlConfigMerger.merge(
                Arrays.asList(user.split("\n", -1)),
                Arrays.asList(shipped.split("\n", -1)),
                parse(user),
                parse(shipped),
                List.of()
        );

        assertTrue(String.join("\n", merged).contains("enable: true  # whether enabled"));
    }

    @Test
    void supplementsMissingCommentsOnExistingKeysWithoutOverwritingUserComments() throws Exception {
        String shipped = String.join("\n",
                "# section header",
                "tab-list:",
                "  # enable flag",
                "  enable: true",
                "  # interval ms",
                "  interval: 1000   # shipped interval",
                "  # ratio",
                "  refresh-ratio: 0.5"
        );
        String user = String.join("\n",
                "tab-list:",
                "  # my enable note",
                "  enable: true",
                "  interval: 2000"
        );

        List<String> merged = YamlConfigMerger.merge(
                Arrays.asList(user.split("\n", -1)),
                Arrays.asList(shipped.split("\n", -1)),
                parse(user),
                parse(shipped),
                List.of()
        );
        String result = String.join("\n", merged);

        assertTrue(result.contains("# section header\ntab-list:"),
                "missing leading comment of an existing container key must be added");
        assertTrue(result.contains("  # interval ms\n  interval: 2000  # shipped interval"),
                "missing leading and inline comments of a changed leaf must be added");
        assertTrue(result.contains("  # ratio\n  refresh-ratio: 0.5"),
                "missing key block keeps its leading comments");
        assertTrue(result.contains("# my enable note"), "user comment must be preserved");
        assertFalse(result.contains("# enable flag"),
                "shipped leading comment must not replace an existing user comment");
        assertFalse(result.contains("# my enable note\n  # enable flag"),
                "shipped leading comment must not be added on top of a user comment");

        List<String> again = YamlConfigMerger.merge(
                merged,
                Arrays.asList(shipped.split("\n", -1)),
                parse(result),
                parse(shipped),
                List.of()
        );
        assertEquals(merged, again, "comment supplement must be idempotent");
    }

    @Test
    void identicalDocumentIsReturnedUnchanged() throws Exception {
        String text = String.join("\n",
                "config-version: 2.0.2",
                "tab-list:",
                "  enable: true"
        );
        List<String> lines = Arrays.asList(text.split("\n", -1));

        List<String> merged = YamlConfigMerger.merge(lines, lines, parse(text), parse(text), List.of());

        assertEquals(lines, merged);
    }

    @Test
    void nestedMissingBlockIsInsertedUnderItsParent() throws Exception {
        String shipped = String.join("\n",
                "channels:",
                "  login:",
                "    display: \"[L]\"",
                "    welcome:",
                "      enable: true"
        );
        String user = String.join("\n",
                "channels:",
                "  login:",
                "    display: \"[L]\""
        );

        List<String> merged = YamlConfigMerger.merge(
                Arrays.asList(user.split("\n", -1)),
                Arrays.asList(shipped.split("\n", -1)),
                parse(user),
                parse(shipped),
                List.of()
        );
        String result = String.join("\n", merged);

        assertTrue(result.contains("display: \"[L]\""), "existing nested key kept");
        assertTrue(result.contains("welcome:"), "missing nested block inserted");
        assertTrue(result.contains("enable: true"), "missing nested leaf inserted");
    }

    @Test
    void missingConfigVersionIsInsertedInShippedOrder() throws Exception {
        String shipped = String.join("\n",
                "# shipped",
                "config-version: 2.0.1",
                "enable: true"
        );
        String user = String.join("\n",
                "# my header",
                "enable: true"
        );

        List<String> merged = YamlConfigMerger.merge(
                Arrays.asList(user.split("\n", -1)),
                Arrays.asList(shipped.split("\n", -1)),
                parse(user),
                parse(shipped),
                List.of()
        );
        String result = String.join("\n", merged);

        assertTrue(result.contains("config-version: 2.0.1"), "missing config-version must be added");
        int header = result.indexOf("# my header");
        int version = result.indexOf("config-version: 2.0.1");
        int enable = result.indexOf("enable: true");
        assertTrue(header >= 0 && header < version && version < enable,
                "config-version must be inserted after the header and before the next key");
    }

    @Test
    void dynamicSubtreeIsNeverInserted() throws Exception {
        String shipped = String.join("\n",
                "config-version: 2.0.2",
                "channels:",
                "  global: true",
                "  channel-list:",
                "    login:",
                "      servers:",
                "        - lobby",
                "    survive:",
                "      servers:",
                "        - server2"
        );
        String user = String.join("\n",
                "config-version: 2.0.2",
                "channels:",
                "  global: true",
                "  channel-list:",
                "    login:",
                "      servers:",
                "        - lobby"
        );

        List<String> merged = YamlConfigMerger.merge(
                Arrays.asList(user.split("\n", -1)),
                Arrays.asList(shipped.split("\n", -1)),
                parse(user),
                parse(shipped),
                List.of(),
                YamlConfigMerger.DEFAULT_SYNC_PATHS,
                Set.of("channels.channel-list")
        );
        String result = String.join("\n", merged);

        assertFalse(result.contains("survive"),
                "user-owned dynamic entry must not be re-inserted by the self-update");
        assertTrue(result.contains("login"), "existing entry must be kept");
    }
}

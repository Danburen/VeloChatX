package cn.nitrowater.waterapi.utils.diff;

import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Comment-preserving, text-level merge of a user config document against the shipped
 * default document.
 *
 * <p>Policy:</p>
 * <ul>
 *   <li><b>missing</b> (present in shipped, absent in user) → the shipped block
 *       (including its leading comments) is inserted;</li>
 *   <li><b>changed</b> (value differs) → the user's value is overwritten with the shipped
 *       value, keeping the user's indentation and inline comment;</li>
 *   <li><b>user-only</b> keys (absent in shipped) → left untouched;</li>
 *   <li><b>missing comments</b> on existing keys (leading when the user block has none, and
 *       inline when the user line has none) are supplemented from the shipped document;
 *       existing user comments are never replaced or removed;</li>
 *   <li>everything else, including user comments and formatting, is preserved verbatim.</li>
 * </ul>
 *
 * <p>Lists are treated as opaque (never rewritten element-by-element).</p>
 *
 * @since 2.1.0
 * @author Danburen
 */
public final class YamlConfigMerger {

    /** Metadata keys that always track the shipped value and are never treated as user config. */
    public static final Set<String> DEFAULT_SYNC_PATHS = Set.of("config-version");

    private YamlConfigMerger() {
    }

    /**
     * Merge {@code userLines} towards {@code shippedLines}.
     *
     * @param userLines    the user's current document lines
     * @param shippedLines the shipped default document lines
     * @param userData     parsed user data
     * @param shippedData  parsed shipped data
     * @param header       comment lines to prepend (may be {@code null}/empty)
     * @return the updated document lines
     */
    public static List<String> merge(List<String> userLines,
                                     List<String> shippedLines,
                                     Map<String, Object> userData,
                                     Map<String, Object> shippedData,
                                     List<String> header) {
        return merge(userLines, shippedLines, userData, shippedData, header, DEFAULT_SYNC_PATHS, Set.of());
    }

    public static List<String> merge(List<String> userLines,
                                     List<String> shippedLines,
                                     Map<String, Object> userData,
                                     Map<String, Object> shippedData,
                                     List<String> header,
                                     Set<String> alwaysSyncPaths) {
        return merge(userLines, shippedLines, userData, shippedData, header, alwaysSyncPaths, Set.of());
    }

    /**
     * Merge with an explicit {@code dynamicPaths} set: shipped blocks under those paths are
     * user-owned (dynamic collections such as {@code channels.channel-list}) and are never
     * inserted, mirroring the dynamic subtrees skipped by {@link YamlConfigDiffer}.
     */
    public static List<String> merge(List<String> userLines,
                                     List<String> shippedLines,
                                     Map<String, Object> userData,
                                     Map<String, Object> shippedData,
                                     List<String> header,
                                     Set<String> alwaysSyncPaths,
                                     Set<String> dynamicPaths) {
        Set<String> dynamic = dynamicPaths == null ? Set.of() : dynamicPaths;
        YamlTextIndex userIndex = YamlTextIndex.of(userLines);
        YamlTextIndex shippedIndex = YamlTextIndex.of(shippedLines);

        List<ConfigDiff> diffs = YamlConfigDiffer.diff(userData, shippedData, true, dynamic);
        Set<String> changedPaths = new HashSet<>();
        for (ConfigDiff diff : diffs) {
            if (diff.getType() == DiffType.CHANGED) {
                changedPaths.add(diff.getPath());
            }
        }

        List<Edit> edits = new ArrayList<>();
        Set<String> inserted = new HashSet<>();
        int seq = 0;
        for (YamlTextIndex.Block block : shippedIndex.blocks()) { // depth-first
            if (isUnderAny(inserted, block.getPath())) {
                continue; // already covered by an inserted ancestor block
            }
            if (isUnderAny(dynamic, block.getPath())) {
                continue; // user-owned subtree: never insert shipped example entries
            }
            YamlTextIndex.Block userBlock = userIndex.get(block.getPath());
            if (userBlock == null) {
                inserted.add(block.getPath());
                edits.add(insert(block, shippedIndex, userIndex, userLines, seq++));
                continue;
            }
            List<String> leading = missingLeadingComments(block, userBlock, shippedLines);
            String userLine = userLines.get(userBlock.getKeyLine());
            String replacement = userLine;
            if (block.isLeaf()) {
                boolean changed = changedPaths.contains(block.getPath());
                if (changed && alwaysSyncPaths.contains(block.getPath())) {
                    // metadata tracks the shipped value, but keeps the user's comment when present
                    replacement = replaceValueLine(userLine, shippedLines.get(block.getKeyLine()));
                } else {
                    // both changed and unchanged leaves keep the user's value; only fill a
                    // missing inline comment so comments stay additive and non-destructive
                    replacement = appendMissingInlineComment(userLine,
                            shippedLines.get(block.getKeyLine()));
                }
            }
            if (!leading.isEmpty() || !replacement.equals(userLine)) {
                List<String> lines = new ArrayList<>(leading.size() + 1);
                lines.addAll(leading);
                lines.add(replacement);
                edits.add(new Edit(userBlock.getKeyLine(), userBlock.getKeyLine() + 1,
                        lines, seq++));
            }
        }

        List<String> result = applyEdits(userLines, edits);
        if (header != null && !header.isEmpty()) {
            List<String> withHeader = new ArrayList<>(header);
            withHeader.addAll(result);
            return withHeader;
        }
        return result;
    }

    /**
     * Apply the difference between two parsed documents ({@code before} → {@code after}) as a
     * comment-preserving text patch: added keys are generated and inserted, removed keys are
     * deleted, changed leaves have their value replaced.
     *
     * <p>This is the "arbitrary before/after" counterpart of {@link #merge}: {@code merge} aligns
     * the user document with the shipped template, while this aligns it with a transformed
     * document. It is the execution engine of config migrations.</p>
     *
     * @param userLines    the current document lines
     * @param before       parsed data before the transform
     * @param after        parsed data after the transform
     * @param dynamicPaths user-owned subtrees to skip (migrations usually pass an empty set)
     * @param header       comment lines to prepend (maybe {@code null}/empty)
     * @return the patched document lines
     */
    public static List<String> mergeDataDiff(List<String> userLines,
                                             Map<String, Object> before,
                                             Map<String, Object> after,
                                             Set<String> dynamicPaths,
                                             List<String> header) {
        Set<String> dynamic = dynamicPaths == null ? Set.of() : dynamicPaths;
        YamlTextIndex userIndex = YamlTextIndex.of(userLines);
        List<ConfigDiff> diffs = YamlConfigDiffer.diff(before, after, true, dynamic);

        List<Edit> edits = new ArrayList<>();
        int seq = 0;
        for (ConfigDiff diff : diffs) {
            String path = diff.getPath();
            YamlTextIndex.Block block = userIndex.get(path);
            switch (diff.getType()) {
                case REMOVED -> {
                    if (block != null) {
                        edits.add(new Edit(block.getStartLine(), block.getEndLine(), List.of(), seq++));
                    }
                }
                case ADDED -> {
                    int at = insertionLineFor(userIndex, userLines, path);
                    edits.add(new Edit(at, at,
                            generatedLines(path, diff.getNewValue(), blockIndent(userIndex, path)), seq++));
                }
                case CHANGED -> {
                    if (block == null) {
                        break;
                    }
                    if (block.isLeaf()) {
                        String original = userLines.get(block.getKeyLine());
                        String comment = trailingComment(original);
                        String line = leadingWhitespace(original) + renderKeyValue(leafKey(path), diff.getNewValue())
                                + (comment != null ? "  " + comment : "");
                        edits.add(new Edit(block.getKeyLine(), block.getKeyLine() + 1, List.of(line), seq++));
                    } else {
                        edits.add(new Edit(block.getStartLine(), block.getEndLine(),
                                generatedLines(path, diff.getNewValue(), block.getIndent()), seq++));
                    }
                }
            }
        }

        List<String> result = applyEdits(userLines, edits);
        if (header != null && !header.isEmpty()) {
            List<String> withHeader = new ArrayList<>(header);
            withHeader.addAll(result);
            return withHeader;
        }
        return result;
    }

    private static int blockIndent(YamlTextIndex index, String path) {
        String parentPath = parentOf(path);
        YamlTextIndex.Block parent = parentPath.isEmpty() ? index.getRoot() : index.get(parentPath);
        return parent == null || parent.getIndent() < 0 ? 0 : parent.getIndent() + 2;
    }

    private static int insertionLineFor(YamlTextIndex index, List<String> lines, String path) {
        String parentPath = parentOf(path);
        YamlTextIndex.Block parent = parentPath.isEmpty() ? index.getRoot() : index.get(parentPath);
        return parent == null ? lines.size() : parent.getEndLine();
    }

    private static String leafKey(String path) {
        int dot = path.lastIndexOf('.');
        return dot < 0 ? path : path.substring(dot + 1);
    }

    /** Render {@code <key>: <value>} (or a nested block) as YAML lines, indented. */
    private static List<String> generatedLines(String path, Object value, int indent) {
        Map<String, Object> wrapper = new LinkedHashMap<>();
        wrapper.put(leafKey(path), value);
        String pad = " ".repeat(Math.max(0, indent));
        List<String> out = new ArrayList<>();
        for (String line : new Yaml(yamlOptions()).dump(wrapper).split("\\R")) {
            out.add(line.isEmpty() ? line : pad + line);
        }
        return out;
    }

    private static String renderKeyValue(String key, Object value) {
        Map<String, Object> wrapper = new LinkedHashMap<>();
        wrapper.put(key, value);
        return new Yaml(yamlOptions()).dump(wrapper).strip();
    }

    private static DumperOptions yamlOptions() {
        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        options.setIndent(2);
        options.setIndicatorIndent(2);
        options.setIndentWithIndicator(true);
        return options;
    }

    private static Edit insert(YamlTextIndex.Block block, YamlTextIndex shippedIndex,
                               YamlTextIndex userIndex, List<String> userLines, int seq) {
        List<String> text = new ArrayList<>(
                shippedIndex.getLines().subList(block.getStartLine(), block.getEndLine()));
        int at = insertionLine(block, shippedIndex, userIndex, userLines);
        return new Edit(at, at, text, seq);
    }

    /**
     * Follow the shipped order: insert after the nearest preceding sibling that already exists
     * in the user document; otherwise at the start of the parent block.
     */
    private static int insertionLine(YamlTextIndex.Block block, YamlTextIndex shippedIndex,
                                     YamlTextIndex userIndex, List<String> userLines) {
        String parentPath = parentOf(block.getPath());
        YamlTextIndex.Block shippedParent = parentPath.isEmpty()
                ? shippedIndex.getRoot()
                : shippedIndex.get(parentPath);
        if (shippedParent != null) {
            int index = shippedParent.getChildren().indexOf(block);
            for (int i = index - 1; i >= 0; i--) {
                YamlTextIndex.Block previous =
                        userIndex.get(shippedParent.getChildren().get(i).getPath());
                if (previous != null) {
                    return previous.getEndLine();
                }
            }
            YamlTextIndex.Block userParent = parentPath.isEmpty()
                    ? userIndex.getRoot()
                    : userIndex.get(parentPath);
            if (userParent != null) {
                return userParent.getKeyLine() >= 0
                        ? userParent.getKeyLine() + 1
                        : firstContentLine(userLines);
            }
        }
        return userLines.size();
    }

    /** First non-blank, non-comment line (so insertions land after the document's header). */
    private static int firstContentLine(List<String> lines) {
        for (int i = 0; i < lines.size(); i++) {
            String trimmed = lines.get(i).trim();
            if (!trimmed.isEmpty() && !trimmed.startsWith("#")) {
                return i;
            }
        }
        return 0;
    }

    private static List<String> applyEdits(List<String> original, List<Edit> edits) {
        // Apply from the bottom up so earlier line indices stay valid.
        edits.sort((a, b) -> a.start != b.start
                ? Integer.compare(b.start, a.start)
                : Integer.compare(b.seq, a.seq));
        List<String> result = new ArrayList<>(original);
        for (Edit edit : edits) {
            for (int i = edit.end - 1; i >= edit.start; i--) {
                result.remove(i);
            }
            result.addAll(edit.start, edit.lines);
        }
        return result;
    }

    private static boolean isUnderAny(Set<String> prefixes, String path) {
        if (prefixes.contains(path)) {
            return true;
        }
        for (String prefix : prefixes) {
            if (path.startsWith(prefix + ".")) {
                return true;
            }
        }
        return false;
    }

    private static String parentOf(String path) {
        int dot = path.lastIndexOf('.');
        return dot < 0 ? "" : path.substring(0, dot);
    }

    /**
     * Shipped leading comments for an existing user key, but only when the user block has no
     * leading comment of its own. Existing user comments are never replaced.
     */
    private static List<String> missingLeadingComments(YamlTextIndex.Block shippedBlock,
                                                       YamlTextIndex.Block userBlock,
                                                       List<String> shippedLines) {
        if (shippedBlock.getStartLine() >= shippedBlock.getKeyLine()
                || userBlock.getStartLine() < userBlock.getKeyLine()) {
            return List.of();
        }
        return shippedLines.subList(shippedBlock.getStartLine(), shippedBlock.getKeyLine());
    }

    /** Append the shipped inline comment when the user line has none. */
    private static String appendMissingInlineComment(String userLine, String shippedLine) {
        String shippedComment = trailingComment(shippedLine);
        if (trailingComment(userLine) == null && shippedComment != null) {
            return userLine.stripTrailing() + "  " + shippedComment;
        }
        return userLine;
    }

    /**
     * Replace the value part of {@code userLine} with the shipped value, keeping the
     * user's indentation and inline comment (falling back to the shipped inline comment when
     * the user line has none).
     */
    private static String replaceValueLine(String userLine, String shippedLine) {
        String indent = leadingWhitespace(userLine);
        String comment = trailingComment(userLine);
        if (comment == null) {
            comment = trailingComment(shippedLine);
        }
        String shippedBody = stripTrailingComment(shippedLine).stripTrailing();
        return indent + shippedBody.stripLeading() + (comment != null ? "  " + comment : "");
    }

    private static String leadingWhitespace(String line) {
        int i = 0;
        while (i < line.length() && Character.isWhitespace(line.charAt(i))) {
            i++;
        }
        return line.substring(0, i);
    }

    /** The inline {@code # ...} comment of a line, or {@code null} when absent. */
    private static String trailingComment(String line) {
        boolean quoted = false;
        char quote = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quoted) {
                if (c == quote) quoted = false;
            } else if (c == '\'' || c == '"') {
                quoted = true;
                quote = c;
            } else if (c == '#' && i > 0 && Character.isWhitespace(line.charAt(i - 1))) {
                return line.substring(i).stripTrailing();
            }
        }
        return null;
    }

    private static String stripTrailingComment(String line) {
        String comment = trailingComment(line);
        return comment == null ? line : line.substring(0, line.length() - comment.length());
    }

    private record Edit(int start, int end, List<String> lines, int seq) {
    }
}

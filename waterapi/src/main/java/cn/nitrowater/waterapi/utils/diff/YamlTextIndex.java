package cn.nitrowater.waterapi.utils.diff;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Indentation-based index over a YAML document's text lines.
 * <p>Maps dotted key paths to the line range of the corresponding block so that a
 * comment-preserving, text-level merge can locate and patch individual keys
 * <b>without re-serialising</b> the document (which would drop every comment).</p>
 *
 * <p>A block spans its key line plus every following line that is indented deeper
 * (its subtree), and optionally the comment lines immediately above the key.</p>
 *
 * <p>List items ({@code - ...}) and multi-line scalars are treated as opaque content
 * of their enclosing block and are not indexed as keys.</p>
 *
 * @since 2.1.0
 * @author Danburen
 */
public final class YamlTextIndex {

    /** A key (and, for nested maps, its subtree) located in the text. */
    public static final class Block {
        private final String path;
        private final String key;
        private final int keyLine;
        private final int startLine; // first line of the block, including leading comments
        private final int endLine;   // exclusive
        private final int indent;
        private final List<Block> children = new ArrayList<>();

        private Block(String path, String key, int keyLine, int startLine, int endLine, int indent) {
            this.path = path;
            this.key = key;
            this.keyLine = keyLine;
            this.startLine = startLine;
            this.endLine = endLine;
            this.indent = indent;
        }

        public String getPath() {
            return path;
        }

        public String getKey() {
            return key;
        }

        public int getKeyLine() {
            return keyLine;
        }

        public int getStartLine() {
            return startLine;
        }

        public int getEndLine() {
            return endLine;
        }

        public int getIndent() {
            return indent;
        }

        public List<Block> getChildren() {
            return children;
        }

        /** Whether this key has a nested map block. */
        public boolean hasChildren() {
            return !children.isEmpty();
        }

        /** Whether the value is a leaf (no nested map). */
        public boolean isLeaf() {
            return children.isEmpty();
        }
    }

    private final List<String> lines;
    private final Block root;
    private final Map<String, Block> byPath = new LinkedHashMap<>();

    private YamlTextIndex(List<String> lines, Block root) {
        this.lines = lines;
        this.root = root;
    }

    /**
     * Build an index for the given document lines.
     *
     * @param lines document lines (no trailing newline elements required)
     * @return the index
     */
    public static YamlTextIndex of(List<String> lines) {
        Block root = new Block("", "", -1, 0, lines.size(), -1);
        YamlTextIndex index = new YamlTextIndex(lines, root);
        index.build(0, lines.size(), -1, "", root);
        return index;
    }

    public List<String> getLines() {
        return lines;
    }

    public Block getRoot() {
        return root;
    }

    /** Look up a block by dotted path, or {@code null} when absent. */
    public Block get(String path) {
        return byPath.get(path);
    }

    /** All indexed blocks in document (depth-first) order. */
    public List<Block> blocks() {
        List<Block> out = new ArrayList<>();
        collect(root, out);
        return out;
    }

    private static void collect(Block block, List<Block> out) {
        for (Block child : block.children) {
            out.add(child);
            collect(child, out);
        }
    }

    private void build(int from, int to, int parentIndent, String parentPath, Block parent) {
        int i = from;
        List<Integer> pendingComments = new ArrayList<>();
        while (i < to) {
            String raw = lines.get(i);
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) {
                i++;
                continue;
            }
            if (trimmed.startsWith("#")) {
                pendingComments.add(i);
                i++;
                continue;
            }
            // list items / document markers are opaque content of the enclosing block
            if (trimmed.startsWith("- ") || trimmed.equals("-") || trimmed.startsWith("---")) {
                i++;
                continue;
            }
            int indent = indentOf(raw);
            if (indent <= parentIndent) {
                break;
            }
            String key = parseKey(trimmed);
            if (key == null) {
                i++;
                continue;
            }
            // block extent: until the next sibling/parent key line. Blank lines and
            // comments only stay inside this block when the next content line is still
            // nested deeper; otherwise they are left for the following key's leading comments.
            int j = i + 1;
            while (j < to) {
                String t = lines.get(j).trim();
                if (t.isEmpty() || t.startsWith("#")) {
                    if (nextContentIndent(lines, j + 1, to) > indent) {
                        j++;
                        continue;
                    }
                    break;
                }
                if (indentOf(lines.get(j)) > indent) {
                    j++;
                    continue;
                }
                break;
            }
            String path = parentPath.isEmpty() ? key : parentPath + "." + key;
            int startLine = pendingComments.isEmpty() ? i : pendingComments.get(0);
            Block block = new Block(path, key, i, startLine, j, indent);
            parent.children.add(block);
            byPath.put(path, block);
            build(i + 1, j, indent, path, block);
            pendingComments.clear();
            i = j;
        }
    }

    /** Indent of the next non-blank, non-comment line, or {@code -1} when none exists. */
    private static int nextContentIndent(List<String> lines, int from, int to) {
        for (int k = from; k < to; k++) {
            String trimmed = lines.get(k).trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            return indentOf(lines.get(k));
        }
        return -1;
    }

    private static int indentOf(String line) {
        int indent = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == ' ') {
                indent++;
            } else if (c == '\t') {
                indent += 4;
            } else {
                break;
            }
        }
        return indent;
    }

    private static String parseKey(String trimmed) {
        int colon = trimmed.indexOf(':');
        if (colon <= 0) {
            return null;
        }
        return trimmed.substring(0, colon).trim();
    }
}

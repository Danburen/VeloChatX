package org.nitrowater.waterapi.domain.config.schema;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * A tree-shaped {@link ItemSchema} declaring required/optional key paths for the items of a
 * dynamic collection.
 * <p>
 * Rules:</p>
 * <ul>
 *   <li>a <b>leaf</b> key is presence-checked only; its value (including lists) is opaque;</li>
 *   <li>a <b>branch</b> key is recursed into when present; a branch value that is not a mapping
 *       is a {@link SchemaViolationType#WRONG_TYPE};</li>
 *   <li>a {@link SchemaRequirement#REQUIRED} key must exist; an {@link SchemaRequirement#OPTIONAL}
 *       key may be absent.</li>
 * </ul>
 *
 * <p>Build one via {@link #builder()}:</p>
 * <pre>{@code
 * KeyItemSchema.builder()
 *     .required("servers")
 *     .optional("welcome", w -> w.required("enable").required("message"))
 *     .build();
 * }</pre>
 *
 * @since 2.1.0
 * @author Danburen
 */
public final class KeyItemSchema implements ItemSchema {

    private final Node root;

    private KeyItemSchema(Node root) {
        this.root = root;
    }

    /** @return an empty builder for a key-tree schema */
    public static Builder builder() {
        return new Builder();
    }

    @Override
    public void validate(SchemaContext context, List<SchemaViolation> violations) {
        walk(context, violations, "", root, context.item());
    }

    @Override
    public Map<String, Object> defaults() {
        Map<String, Object> defaults = new LinkedHashMap<>();
        collectDefaults(root, "", defaults);
        return defaults;
    }

    private static void collectDefaults(Node node, String prefix, Map<String, Object> out) {
        for (Map.Entry<String, Node> entry : node.children.entrySet()) {
            String path = prefix.isEmpty() ? entry.getKey() : prefix + "." + entry.getKey();
            Node child = entry.getValue();
            if (child.children.isEmpty()) {
                if (child.defaultValue != null) {
                    out.put(path, child.defaultValue);
                }
            } else {
                collectDefaults(child, path, out);
            }
        }
    }

    private static void walk(SchemaContext context, List<SchemaViolation> violations,
                             String prefix, Node parent, Map<String, Object> item) {
        for (Map.Entry<String, Node> entry : parent.children.entrySet()) {
            String key = entry.getKey();
            Node node = entry.getValue();
            String keyPath = prefix.isEmpty() ? key : prefix + "." + key;

            if (!item.containsKey(key)) {
                if (node.requirement == SchemaRequirement.REQUIRED) {
                    violations.add(new SchemaViolation(context.configName(), context.collectionPath(),
                            context.itemName(), keyPath, SchemaViolationType.MISSING_KEY));
                }
                continue;
            }
            // Leaf: existence is enough, the value is opaque (lists included).
            if (node.children.isEmpty()) {
                continue;
            }
            Object value = item.get(key);
            if (value instanceof Map<?, ?> childMap) {
                walk(context, violations, keyPath, node, castMap(childMap));
            } else if (value instanceof List<?>) {
                // List branch: element-level validation is deferred (strict validation later).
            } else {
                violations.add(new SchemaViolation(context.configName(), context.collectionPath(),
                        context.itemName(), keyPath, SchemaViolationType.WRONG_TYPE));
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castMap(Map<?, ?> map) {
        return (Map<String, Object>) map;
    }

    /** Mutable builder; a schema tree is immutable once {@link #build()} has been called. */
    public static final class Builder {

        private final Node root = new Node(null, null);

        private Builder() {
        }

        /** Declare a required leaf key. */
        public Builder required(String key) {
            putChild(root, key, new Node(SchemaRequirement.REQUIRED, null));
            return this;
        }

        /** Declare an optional leaf key. */
        public Builder optional(String key) {
            putChild(root, key, new Node(SchemaRequirement.OPTIONAL, null));
            return this;
        }

        /** Declare a required leaf key with a fallback default value. */
        public Builder required(String key, Object defaultValue) {
            putChild(root, key, new Node(SchemaRequirement.REQUIRED, defaultValue));
            return this;
        }

        /** Declare an optional leaf key with a fallback default value. */
        public Builder optional(String key, Object defaultValue) {
            putChild(root, key, new Node(SchemaRequirement.OPTIONAL, defaultValue));
            return this;
        }

        /** Declare a required branch key whose children are declared by {@code nested}. */
        public Builder required(String key, Consumer<Builder> nested) {
            return branch(key, SchemaRequirement.REQUIRED, nested);
        }

        /** Declare an optional branch key whose children are declared by {@code nested}. */
        public Builder optional(String key, Consumer<Builder> nested) {
            return branch(key, SchemaRequirement.OPTIONAL, nested);
        }

        public KeyItemSchema build() {
            return new KeyItemSchema(root);
        }

        private Builder branch(String key, SchemaRequirement requirement, Consumer<Builder> nested) {
            if (nested == null) {
                putChild(root, key, new Node(requirement, null));
                return this;
            }
            Builder child = new Builder();
            nested.accept(child);
            Node node = new Node(requirement, null);
            node.children.putAll(child.root.children);
            putChild(root, key, node);
            return this;
        }

        private static void putChild(Node parent, String key, Node node) {
            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException("Schema key must not be blank");
            }
            if (parent.children.putIfAbsent(key, node) != null) {
                throw new IllegalStateException("Duplicate schema declaration for key: " + key);
            }
        }
    }

    private static final class Node {
        /** {@code null} for the synthetic root. */
        private final SchemaRequirement requirement;
        /** Declared fallback value for a leaf; {@code null} when the schema declares none. */
        private final Object defaultValue;
        private final Map<String, Node> children = new LinkedHashMap<>();

        private Node(SchemaRequirement requirement, Object defaultValue) {
            this.requirement = requirement;
            this.defaultValue = defaultValue;
        }
    }
}

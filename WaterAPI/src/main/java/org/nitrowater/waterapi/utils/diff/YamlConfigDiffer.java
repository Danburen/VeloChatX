package org.nitrowater.waterapi.utils.diff;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class YamlConfigDiffer {
    private YamlConfigDiffer() {};

    /**
     * Diff two yaml config
     * @param base      {@link Map} base config
     * @param target    {@link Map} target config
     * @return          {@link List<ConfigDiff>} config diff results
     */
    public static List<ConfigDiff> diff(Map<String, Object> base, Map<String, Object> target) {
        return diff(base, target, false, Set.of());
    }

    /**
     * Diff two yaml config.
     *
     * @param base        {@link Map} base config
     * @param target      {@link Map} target config
     * @param listsOpaque when {@code true}, lists are compared as whole values instead of
     *                    element-by-element. Use this when list contents are user-owned
     *                    (e.g. message/server lists) and must not be rewritten by index.
     * @return            {@link List<ConfigDiff>} config diff results
     */
    public static List<ConfigDiff> diff(Map<String, Object> base, Map<String, Object> target,
                                        boolean listsOpaque) {
        return diff(base, target, listsOpaque, Set.of());
    }

    /**
     * Diff two yaml config.
     *
     * @param base         {@link Map} base config
     * @param target       {@link Map} target config
     * @param listsOpaque  when {@code true}, lists are compared as whole values instead of
     *                     element-by-element. Use this when list contents are user-owned
     *                     (e.g. message/server lists) and must not be rewritten by index.
     * @param dynamicPaths fully-qualified paths whose entire subtree is user-owned
     *                     (dynamic collections such as {@code channels.channel-list}): neither
     *                     additions, removals nor value changes under them are reported.
     * @return             {@link List<ConfigDiff>} config diff results
     */
    public static List<ConfigDiff> diff(Map<String, Object> base, Map<String, Object> target,
                                        boolean listsOpaque, Set<String> dynamicPaths) {
        List<ConfigDiff> diffs = new ArrayList<>();
        Set<String> dynamic = dynamicPaths == null ? Set.of() : dynamicPaths;
        compareMaps("", base, target, diffs, listsOpaque, dynamic);
        return diffs;
    }

    private static void compareMaps(String path, Map<String, Object> base,
                             Map<String, Object> target, List<ConfigDiff> diffs,
                             boolean listsOpaque, Set<String> dynamicPaths) {
        // check missing keys
        for (String key : base.keySet()) {
            String currentPath = child(path, key);
            if (dynamicPaths.contains(currentPath)) {
                continue; // user-owned subtree: never report additions/removals under it
            }
            if (!target.containsKey(key)) {
                diffs.add(new ConfigDiff(currentPath, DiffType.REMOVED, base.get(key), null));
            } else {
                compareValues(currentPath, base.get(key), target.get(key), diffs, listsOpaque, dynamicPaths);
            }
        }
        // check added keys
        for (String key : target.keySet()) {
            String currentPath = child(path, key);
            if (dynamicPaths.contains(currentPath)) {
                continue;
            }
            if (!base.containsKey(key)) {
                diffs.add(new ConfigDiff(currentPath, DiffType.ADDED,
                        null, target.get(key)));
            }
        }
    }

    private static void compareValues(String path, Object baseVal, Object targetVal, List<ConfigDiff> diffs,
                                      boolean listsOpaque, Set<String> dynamicPaths) {
        // filter null
        if (baseVal == null && targetVal == null) return;
        if (baseVal == null || targetVal == null) {
            diffs.add(new ConfigDiff(path, DiffType.CHANGED, baseVal, targetVal));
            return;
        }
        // recursion process map
        if (baseVal instanceof Map && targetVal instanceof Map) {
            compareMaps(path, (Map<String, Object>) baseVal,
                    (Map<String, Object>) targetVal, diffs, listsOpaque, dynamicPaths);
            return;
        }
        // recursion traversal
        if (baseVal instanceof List && targetVal instanceof List) {
            if (listsOpaque) {
                if (!listEquals((List<?>) baseVal, (List<?>) targetVal)) {
                    diffs.add(new ConfigDiff(path, DiffType.CHANGED, baseVal, targetVal));
                }
                return;
            }
            compareLists(path, (List<?>) baseVal, (List<?>) targetVal, diffs, false);
            return;
        }
        if (!valueEquals(baseVal, targetVal)) {
            diffs.add(new ConfigDiff(path, DiffType.CHANGED, baseVal, targetVal));
        }
    }

    private static void compareLists(String path, List<?> base, List<?> target,
                              List<ConfigDiff> diffs, boolean listsOpaque) {
        int size = Math.min(base.size(), target.size());
        for (int i = 0; i < size; i++) {
            compareValues(path + "[" + i + "]", base.get(i), target.get(i), diffs, listsOpaque, Set.of());
        }
        if (base.size() > target.size()) {
            diffs.add(new ConfigDiff(path, DiffType.REMOVED, base.subList(target.size(), base.size()), null));
        } else if (target.size() > base.size()) {
            diffs.add(new ConfigDiff(path, DiffType.ADDED, null, target.subList(base.size(), base.size())));
        }
    }

    private static String child(String path, String key) {
        return path.isEmpty() ? key : path + "." + key;
    }

    /**
     * Compare two scalar values, treating numbers of different boxed types as equal when
     * their numeric value is equal (e.g. {@code 1000} vs {@code 1000.0}).
     */
    private static boolean valueEquals(Object a, Object b) {
        if (a instanceof Number na && b instanceof Number nb) {
            return new BigDecimal(na.toString()).compareTo(new BigDecimal(nb.toString())) == 0;
        }
        return Objects.equals(a, b);
    }

    private static boolean listEquals(List<?> a, List<?> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            if (!valueEquals(a.get(i), b.get(i))) return false;
        }
        return true;
    }
}

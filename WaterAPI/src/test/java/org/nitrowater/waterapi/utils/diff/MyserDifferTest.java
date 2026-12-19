package org.nitrowater.waterapi.utils.diff;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MyserDifferTest {

    @Test
    void identicalLists() {
        var base = List.of("Hello", "World", "Java");
        var target = List.of("Hello", "World", "Java");

        var result = MyserDiffer.diff(base, target);

        printDiff(base, target, result);
        assertTrue(result.stream().allMatch(d -> d.getType() == DiffType.EQUAL));
    }

    @Test
    void addSentence() {
        var base = List.of("Hello", "Java");
        var target = List.of("Hello", "Beautiful", "Java");

        var result = MyserDiffer.diff(base, target);

        printDiff(base, target, result);
        assertEquals(3, result.size());
        assertEquals(DiffType.ADDED, result.get(1).getType());
    }

    @Test
    void removeSentence() {
        var base = List.of("Hello", "Beautiful", "World");
        var target = List.of("Hello", "World");

        var result = MyserDiffer.diff(base, target);

        printDiff(base, target, result);
        assertEquals(3, result.size());
        assertEquals(DiffType.REMOVED, result.get(1).getType());
    }

    @Test
    void replaceSentence() {
        var base = List.of("Hello", "Bad", "World");
        var target = List.of("Hello", "Good", "World");

        var result = MyserDiffer.diff(base, target);

        printDiff(base, target, result);
        assertEquals(DiffType.REMOVED, result.get(1).getType());
        assertEquals(DiffType.ADDED, result.get(2).getType());
    }

    @Test
    void completelyDifferent() {
        var base = List.of("foo", "bar");
        var target = List.of("baz", "qux");

        var result = MyserDiffer.diff(base, target);

        printDiff(base, target, result);
        assertEquals(4, result.size());
    }

    @Test
    void emptyToTarget() {
        List<String> base = List.of();
        var target = List.of("Hello", "World");

        var result = MyserDiffer.diff(base, target);

        printDiff(base, target, result);
        assertEquals(2, result.size());
    }

    /**
     * 打印直观的 diff 结果
     * - REMOVED: -value
     * + ADDED:   +value
     *   EQUAL:   value
     */
    private void printDiff(List<String> base, List<String> target, List<Diff<String>> diffs) {
        System.out.println("═══════════════════════════════════════════");
        System.out.println("Base:   " + base);
        System.out.println("Target: " + target);
        System.out.println("───────────────────────────────────────────");
        diffs.forEach(d -> {
            String prefix = switch (d.getType()) {
                case REMOVED -> " - ";
                case ADDED   -> " + ";
                case EQUAL   -> "   ";
                case CHANGED -> " M ";
            };
            System.out.println(prefix + d.getValue());
        });
        System.out.println("═══════════════════════════════════════════\n");
    }
}

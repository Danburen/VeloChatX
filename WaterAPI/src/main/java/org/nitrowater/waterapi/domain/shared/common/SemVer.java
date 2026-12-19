package org.nitrowater.waterapi.domain.shared.common;

import org.nitrowater.waterapi.utils.StringUtil;

import java.util.Objects;

public class SemVer implements Comparable<SemVer> {
    private final int major;
    private final int minor;
    private final int patch;
    private final String preRelease;  // pre-release version，e.g "alpha", "rc.1"
    private final String build;       // build meta，e.g "build.123"

    public SemVer(int major, int minor, int patch, String preRelease, String build) {
        this.major = major;
        this.minor = minor;
        this.patch = patch;
        this.preRelease = preRelease;
        this.build = build;
    }

    public SemVer(int major, int minor, int patch) {
        this.major = major;
        this.minor = minor;
        this.patch = patch;
        this.preRelease = null;
        this.build = null;
    }

    @Override
    public int compareTo(SemVer other) {
        int cmp = Integer.compare(this.major, other.major);
        if (cmp != 0) return cmp;

        cmp = Integer.compare(this.minor, other.minor);
        if (cmp != 0) return cmp;

        cmp = Integer.compare(this.patch, other.patch);
        if (cmp != 0) return cmp;
        // compare pre-release
        // has pre-lease < no -pre-release, compare char by char
        return comparePreRelease(this.preRelease, other.preRelease);
    }

    public static SemVer parse(String version){
        if(StringUtil.isBlank(version)){
            throw new IllegalArgumentException("Version string cannot be null or empty");
        }
        // remove 'v' prefix
        String v = version.startsWith("v") || version.startsWith("V")
                ? version.substring(1)
                : version;
        // remove build meta e.g: 1.1.1+build.456
        String[] buildParts = v.split("\\+", 2);
        String build = buildParts.length > 1 ? buildParts[1] : null;
        v = buildParts[0];
        // remove pre parts e.g 1.1.1-alpha, *-beta, *-rc.x
        String[] preParts = v.split("-", 2);
        String preRelease = preParts.length > 1 ? preParts[1] : null;
        v = preParts[0];
        // split major, minor, patch
        String[] nums = v.split("\\.");
        if (nums.length < 1 || nums.length > 3) {
            throw new IllegalArgumentException("Invalid version format: " + version);
        }
        int major = parseNumber(nums[0], "major");
        int minor = nums.length > 1 ? parseNumber(nums[1], "minor") : 0;
        int patch = nums.length > 2 ? parseNumber(nums[2], "patch") : 0;
        return new SemVer(major, minor, patch, preRelease, build);
    }

    private static int parseNumber(String s, String field) {
        try {
            int val = Integer.parseInt(s);
            if (val < 0) {
                throw new IllegalArgumentException(field + " version cannot be negative: " + s);
            }
            return val;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid " + field + " version: " + s);
        }
    }

    /**
     * Pre-release compare rule(reference to SemVer rules)：
     * - null(stable) > any pre-release version
     * - split with <code>.</code>, compare char by char
     * - pure digital number compare
     * - words compare with ASCII dictionary order
     * - digital character < word character
     */
    private static int comparePreRelease(String a, String b) {
        // stable first
        if (a == null && b == null) return 0;
        if (a == null) return 1;   // stable > pre-release
        if (b == null) return -1;
        String[] aParts = a.split("\\.");
        String[] bParts = b.split("\\.");
        int minLen = Math.min(aParts.length, bParts.length);

        for (int i = 0; i < minLen; i++) {
            int cmp = comparePreReleaseIdentifier(aParts[i], bParts[i]);
            if (cmp != 0) return cmp;
        }
        // prefix same, longer length first e.g. 1.0.0-alpha < 1.0.0-alpha.1
        return Integer.compare(aParts.length, bParts.length);
    }

    private static int comparePreReleaseIdentifier(String a, String b) {
        boolean aIsNum = a.matches("\\d+");
        boolean bIsNum = b.matches("\\d+");
        if (aIsNum && bIsNum) {
            // digital , compase with number value
            int aNum = Integer.parseInt(a);
            int bNum = Integer.parseInt(b);
            return Integer.compare(aNum, bNum);
        }
        if (aIsNum) return -1;  // number < letter
        if (bIsNum) return 1;
        // mixed, compare with ascii dictionary
        return a.compareTo(b);
    }

    public boolean isGreaterThan(SemVer other) { return compareTo(other) > 0; }
    public boolean isGreaterThanOrEqual(SemVer other) { return compareTo(other) >= 0; }
    public boolean isLessThan(SemVer other) { return compareTo(other) < 0; }
    public boolean isLessThanOrEqual(SemVer other) { return compareTo(other) <= 0; }
    public boolean isCompatibleWith(SemVer other) {
        return this.major == other.major && this.compareTo(other) >= 0;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SemVer other)) return false;
        return major == other.major && minor == other.minor && patch == other.patch
                && Objects.equals(preRelease, other.preRelease);
        // build do not involve into compare.
    }

    @Override
    public int hashCode() {
        return Objects.hash(major, minor, patch, preRelease);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(major).append('.').append(minor).append('.').append(patch);
        if (preRelease != null) sb.append('-').append(preRelease);
        if (build != null) sb.append('+').append(build);
        return sb.toString();
    }

    // Getters
    public int getMajor() { return major; }
    public int getMinor() { return minor; }
    public int getPatch() { return patch; }
    public String getPreRelease() { return preRelease; }
    public String getBuild() { return build; }
}

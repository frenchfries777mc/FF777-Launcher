package dev.ff777.launcher.mods;

import java.util.Collection;

/**
 * Modrinth's "performance impact" tags for shader packs. A pack lists every profile it ships, from its lightest to
 * its heaviest, so a pack is described by a range.
 */
public enum ShaderGrade {
    POTATO("potato"),
    LOW("low"),
    MEDIUM("medium"),
    HIGH("high"),
    /** Made for screenshots and video, not for playing. */
    SCREENSHOT("screenshot");

    public final String tag;

    ShaderGrade(String tag) {
        this.tag = tag;
    }

    /** Lightest and heaviest profile of a pack; both null when the pack has no performance tags. */
    public record Range(ShaderGrade lightest, ShaderGrade heaviest) {
        public boolean known() {
            return lightest != null;
        }

        /** True when the lightest profile is within what the computer handles ({@code max}). */
        public boolean fits(ShaderGrade max) {
            return known() && max != null && lightest.ordinal() <= max.ordinal();
        }
    }

    public static Range range(Collection<String> categories) {
        ShaderGrade lightest = null;
        ShaderGrade heaviest = null;
        for (ShaderGrade g : values()) {
            if (categories.contains(g.tag)) {
                if (lightest == null) lightest = g;
                heaviest = g;
            }
        }
        return new Range(lightest, heaviest);
    }
}

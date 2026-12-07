package dev.ff777.launcher.util;

import java.util.ArrayList;
import java.util.List;

/** Compares Minecraft release numbers: {@code 1.8.9 < 1.16.5 < 1.20.4 < 26.3}. Snapshots count as newest. */
public final class GameVersions {
    private GameVersions() {
    }

    /** True when {@code version} is {@code minimum} or newer. */
    public static boolean atLeast(String version, String minimum) {
        return compare(version, minimum) >= 0;
    }

    public static int compare(String a, String b) {
        List<Integer> x = parts(a);
        List<Integer> y = parts(b);
        for (int i = 0; i < Math.max(x.size(), y.size()); i++) {
            int p = i < x.size() ? x.get(i) : 0;
            int q = i < y.size() ? y.get(i) : 0;
            if (p != q) return Integer.compare(p, q);
        }
        return 0;
    }

    private static List<Integer> parts(String version) {
        List<Integer> out = new ArrayList<>();
        if (version == null) return out;
        // Weekly snapshots such as 24w14a, and anything else unexpected, are treated as the newest versions.
        if (!version.matches("\\d+(\\.\\d+)*([-+ ].*)?")) {
            out.add(Integer.MAX_VALUE);
            return out;
        }
        String release = version.split("[-+ ]", 2)[0];
        for (String p : release.split("\\.")) {
            try {
                out.add(Integer.parseInt(p));
            } catch (NumberFormatException e) {
                out.add(0);
            }
        }
        return out;
    }
}

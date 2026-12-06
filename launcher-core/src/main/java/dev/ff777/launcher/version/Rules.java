package dev.ff777.launcher.version;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.ff777.launcher.util.OsInfo;

import java.util.Map;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Evaluates the {@code rules} arrays of Mojang version files.
 *
 * <p>No rules means allowed. Otherwise the result starts as disallowed and every matching rule sets it to its
 * action, so the last matching rule wins.
 */
public final class Rules {
    private Rules() {
    }

    public static boolean allowed(JsonArray rules, RuleContext ctx) {
        if (rules == null || rules.size() == 0) return true;
        boolean allowed = false;
        for (JsonElement element : rules) {
            if (!element.isJsonObject()) continue;
            JsonObject rule = element.getAsJsonObject();
            if (matches(rule, ctx)) {
                allowed = "allow".equals(Json.string(rule, "action"));
            }
        }
        return allowed;
    }

    static boolean matches(JsonObject rule, RuleContext ctx) {
        JsonObject os = Json.object(rule, "os");
        if (os != null && !matchesOs(os, ctx.os)) return false;
        JsonObject features = Json.object(rule, "features");
        if (features != null) {
            for (Map.Entry<String, JsonElement> entry : features.entrySet()) {
                boolean wanted = entry.getValue().isJsonPrimitive() && entry.getValue().getAsBoolean();
                if (ctx.feature(entry.getKey()) != wanted) return false;
            }
        }
        return true;
    }

    private static boolean matchesOs(JsonObject os, OsInfo info) {
        String name = Json.string(os, "name");
        if (name != null && !name.equals(info.family.mojangName)) return false;

        String arch = Json.string(os, "arch");
        if (arch != null) {
            boolean ok = arch.equals("x86") ? info.isX86() : arch.equalsIgnoreCase(info.arch);
            if (!ok) return false;
        }

        String version = Json.string(os, "version");
        if (version != null) {
            try {
                if (!Pattern.compile(version).matcher(info.version).find()) return false;
            } catch (PatternSyntaxException e) {
                return false;
            }
        }

        JsonObject range = Json.object(os, "versionRange");
        if (range != null) {
            String min = Json.string(range, "min");
            String max = Json.string(range, "max");
            if (min != null && compareVersions(info.version, min) < 0) return false;
            if (max != null && compareVersions(info.version, max) >= 0) return false;
        }
        return true;
    }

    /**
     * Compares dotted versions. When the machine's version has fewer parts than the bound and all shared parts are
     * equal (Java reports Windows 10 and 11 as just "10.0", without the build number), the machine is treated as the
     * newer one, because current Java runtimes only support current builds anyway.
     */
    static int compareVersions(String actual, String bound) {
        String[] a = actual.split("\\.");
        String[] b = bound.split("\\.");
        for (int i = 0; i < b.length; i++) {
            if (i >= a.length) return 1;
            int cmp = Long.compare(number(a[i]), number(b[i]));
            if (cmp != 0) return cmp;
        }
        return a.length > b.length ? 1 : 0;
    }

    private static long number(String part) {
        int end = 0;
        while (end < part.length() && Character.isDigit(part.charAt(end))) end++;
        if (end == 0) return 0;
        try {
            return Long.parseLong(part.substring(0, Math.min(end, 18)));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}

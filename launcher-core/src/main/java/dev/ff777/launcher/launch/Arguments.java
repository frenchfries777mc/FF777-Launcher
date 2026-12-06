package dev.ff777.launcher.launch;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.ff777.launcher.version.Json;
import dev.ff777.launcher.version.RuleContext;
import dev.ff777.launcher.version.Rules;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Turns version file argument lists into plain strings: applies rules, then fills in {@code ${placeholders}}. */
public final class Arguments {
    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([A-Za-z0-9_]+)}");

    private Arguments() {
    }

    public static List<String> evaluate(List<JsonElement> args, RuleContext ctx) {
        List<String> out = new ArrayList<>();
        for (JsonElement arg : args) {
            if (arg.isJsonPrimitive()) {
                out.add(arg.getAsString());
            } else if (arg.isJsonObject()) {
                JsonObject obj = arg.getAsJsonObject();
                if (!Rules.allowed(Json.array(obj, "rules"), ctx)) continue;
                JsonElement value = obj.get("value");
                if (value == null) continue;
                if (value.isJsonArray()) {
                    for (JsonElement v : (JsonArray) value) out.add(v.getAsString());
                } else if (value.isJsonPrimitive()) {
                    out.add(value.getAsString());
                }
            }
        }
        return out;
    }

    /** Pre-1.13 {@code minecraftArguments}: a single space separated string. */
    public static List<String> splitLegacy(String args) {
        List<String> out = new ArrayList<>();
        for (String part : args.trim().split("\\s+")) {
            if (!part.isEmpty()) out.add(part);
        }
        return out;
    }

    /** Replaces known placeholders; unknown ones are left as they are, like the official launcher does. */
    public static String substitute(String arg, Map<String, String> values) {
        Matcher m = PLACEHOLDER.matcher(arg);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String value = values.get(m.group(1));
            m.appendReplacement(sb, Matcher.quoteReplacement(value != null ? value : m.group()));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /** True when any (possibly rule-guarded) argument asks for this feature, e.g. {@code is_quick_play_multiplayer}. */
    public static boolean mentionsFeature(List<JsonElement> args, String feature) {
        for (JsonElement arg : args) {
            if (!arg.isJsonObject()) continue;
            JsonArray rules = Json.array(arg.getAsJsonObject(), "rules");
            if (rules == null) continue;
            for (JsonElement rule : rules) {
                JsonObject features = Json.object(rule.getAsJsonObject(), "features");
                if (features != null && features.has(feature)) return true;
            }
        }
        return false;
    }
}

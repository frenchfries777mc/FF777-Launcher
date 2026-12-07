package dev.ff777.launcher.cli;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Minimal parser: positionals, {@code --key value} (repeatable), {@code --key=value} and boolean {@code --flag}. */
final class CliArgs {
    private static final Set<String> FLAGS = Set.of("help", "dry-run", "snapshots", "all", "updates");

    private final List<String> positional = new ArrayList<>();
    private final Map<String, List<String>> options = new HashMap<>();
    private final Set<String> flags = new HashSet<>();

    static CliArgs parse(List<String> argv) {
        CliArgs args = new CliArgs();
        for (int i = 0; i < argv.size(); i++) {
            String a = argv.get(i);
            if (a.startsWith("--") && a.length() > 2) {
                String key = a.substring(2);
                String value = null;
                int eq = key.indexOf('=');
                if (eq >= 0) {
                    value = key.substring(eq + 1);
                    key = key.substring(0, eq);
                }
                if (FLAGS.contains(key) && value == null) {
                    args.flags.add(key);
                    continue;
                }
                if (value == null) {
                    if (i + 1 >= argv.size()) throw new IllegalArgumentException("--" + key + " needs a value");
                    value = argv.get(++i);
                }
                args.options.computeIfAbsent(key, k -> new ArrayList<>()).add(value);
            } else {
                args.positional.add(a);
            }
        }
        return args;
    }

    String positional(int index) {
        return index < positional.size() ? positional.get(index) : null;
    }

    List<String> positionals() {
        return positional;
    }

    String option(String key) {
        List<String> values = options.get(key);
        return values == null || values.isEmpty() ? null : values.get(values.size() - 1);
    }

    List<String> options(String key) {
        List<String> values = options.get(key);
        return values == null ? List.of() : values;
    }

    boolean flag(String key) {
        return flags.contains(key);
    }
}

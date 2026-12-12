package dev.ff777.launcher.perf;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * The game's {@code options.txt}: one {@code key:value} per line. Only the keys that are set change; every other
 * line (key bindings, sounds, anything a newer game version adds) is written back untouched and in order.
 */
public final class OptionsFile {
    private final List<String> lines;

    private OptionsFile(List<String> lines) {
        this.lines = lines;
    }

    public static OptionsFile load(Path file) throws IOException {
        if (!Files.isRegularFile(file)) return new OptionsFile(new ArrayList<>());
        return new OptionsFile(new ArrayList<>(Files.readAllLines(file, StandardCharsets.UTF_8)));
    }

    public static OptionsFile parse(String text) {
        return new OptionsFile(new ArrayList<>(text.lines().toList()));
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }

    public boolean has(String key) {
        return index(key) >= 0;
    }

    /** The raw value (quotes included), or null. */
    public String get(String key) {
        int i = index(key);
        return i < 0 ? null : lines.get(i).substring(key.length() + 1);
    }

    /** Sets the raw value, replacing the existing line or adding one at the end. */
    public void set(String key, String rawValue) {
        String line = key + ":" + rawValue;
        int i = index(key);
        if (i >= 0) lines.set(i, line);
        else lines.add(line);
    }

    /** Sets a text value, quoted when the file already quotes it (newer versions) or when {@code quoteNew}. */
    public void setText(String key, String value, boolean quoteNew) {
        String old = get(key);
        boolean quoted = old != null ? old.startsWith("\"") : quoteNew;
        set(key, quoted ? "\"" + value + "\"" : value);
    }

    /** Text value without the quotes newer versions add, or null. */
    public String text(String key) {
        String v = get(key);
        if (v == null) return null;
        return v.length() >= 2 && v.startsWith("\"") && v.endsWith("\"") ? v.substring(1, v.length() - 1) : v;
    }

    /** Keys in file order (lines without a ':' are skipped). */
    public List<String> keys() {
        List<String> out = new ArrayList<>();
        for (String line : lines) {
            int colon = line.indexOf(':');
            if (colon > 0) out.add(line.substring(0, colon));
        }
        return out;
    }

    /** Removes the line for {@code key}, if any. */
    public void remove(String key) {
        int i = index(key);
        if (i >= 0) lines.remove(i);
    }

    public String serialize() {
        return String.join("\n", lines) + (lines.isEmpty() ? "" : "\n");
    }

    public void save(Path file) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        Path temp = file.resolveSibling(file.getFileName() + ".ff777tmp");
        Files.writeString(temp, serialize(), StandardCharsets.UTF_8);
        try {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private int index(String key) {
        String prefix = key + ":";
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).startsWith(prefix)) return i;
        }
        return -1;
    }
}

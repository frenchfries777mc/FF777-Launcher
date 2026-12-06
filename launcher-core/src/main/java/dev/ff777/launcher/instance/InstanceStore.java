package dev.ff777.launcher.instance;

import com.google.gson.JsonParseException;
import dev.ff777.launcher.LauncherHome;
import dev.ff777.launcher.version.Json;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/** Instances live in {@code <home>/instances/<name>/} with {@code instance.json} and a {@code minecraft/} game folder. */
public final class InstanceStore {
    private static final String NAME_PATTERN = "[A-Za-z0-9][A-Za-z0-9._-]{0,63}";

    private final LauncherHome home;

    public InstanceStore(LauncherHome home) {
        this.home = home;
    }

    public static void checkName(String name) {
        if (name == null || !name.matches(NAME_PATTERN)) {
            throw new IllegalArgumentException("Instance names use letters, digits, '.', '_' or '-' (max 64): " + name);
        }
    }

    public Path dir(String name) {
        checkName(name);
        return home.instances().resolve(name);
    }

    public Path gameDir(Instance instance) {
        return dir(instance.name).resolve("minecraft");
    }

    public Path modsDir(Instance instance) {
        return gameDir(instance).resolve("mods");
    }

    public boolean exists(String name) {
        return Files.isRegularFile(dir(name).resolve("instance.json"));
    }

    public Instance load(String name) throws IOException {
        Path file = dir(name).resolve("instance.json");
        if (!Files.isRegularFile(file)) throw new IOException("No instance named " + name);
        Instance instance;
        try {
            instance = Json.GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Instance.class);
        } catch (JsonParseException e) {
            throw new IOException("Broken instance file " + file + ": " + e.getMessage(), e);
        }
        if (instance == null) throw new IOException("Empty instance file " + file);
        instance.name = name;
        if (instance.mods == null) instance.mods = new ArrayList<>();
        return instance;
    }

    public void save(Instance instance) throws IOException {
        Path dir = dir(instance.name);
        Files.createDirectories(dir);
        Path file = dir.resolve("instance.json");
        Path temp = dir.resolve("instance.json.tmp");
        Files.writeString(temp, Json.GSON.toJson(instance), StandardCharsets.UTF_8);
        try {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** Deletes an instance with its game folder (worlds included). Shared game files stay. */
    public void delete(String name) throws IOException {
        Path dir = dir(name);
        if (!Files.isDirectory(dir)) return;
        try (var walk = Files.walk(dir)) {
            for (Path p : (Iterable<Path>) walk.sorted(java.util.Comparator.reverseOrder())::iterator) {
                Files.deleteIfExists(p);
            }
        }
    }

    public List<String> names() throws IOException {
        List<String> names = new ArrayList<>();
        if (!Files.isDirectory(home.instances())) return names;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(home.instances())) {
            for (Path p : stream) {
                String name = p.getFileName().toString();
                if (name.matches(NAME_PATTERN) && Files.isRegularFile(p.resolve("instance.json"))) names.add(name);
            }
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return names;
    }
}

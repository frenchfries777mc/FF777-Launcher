package dev.ff777.launcher.instance;

import dev.ff777.launcher.perf.OptionsFile;
import dev.ff777.launcher.util.GameVersions;
import dev.ff777.launcher.version.Json;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Copies instances and settings between instances.
 *
 * <ul>
 *   <li>{@link #cloneInstance}: a new instance with the same version, loader, mods, packs and settings. Logs, crash
 *   reports, backups and loader caches are left behind; worlds only when asked. Play time starts again at zero.</li>
 *   <li>{@link #copySettings}: game options, the FF777 settings and/or the server list from one instance into another.
 *   Key bindings are translated when the two versions store them differently (1.13 changed the format).</li>
 * </ul>
 */
public final class InstanceCopier {
    /** Top-level folders of a game folder that a copy never takes. */
    static final Set<String> SKIPPED = Set.of("logs", "crash-reports", "backups", ".fabric", ".mixin.out");
    static final String WORLDS = "saves";
    static final String FF777_CONFIG = "config/ff777client.json";

    /** What {@link #copySettings} can copy. */
    public enum Part { OPTIONS, FF777, SERVERS }

    private InstanceCopier() {
    }

    // ---- clone -------------------------------------------------------------------------------------------------

    /**
     * Creates {@code newName} as a copy of {@code source}. The files are copied into a hidden folder first and only
     * moved into place once complete, so a failed copy leaves no half instance behind.
     */
    public static Instance cloneInstance(InstanceStore store, Instance source, String newName, boolean includeWorlds)
            throws IOException {
        InstanceStore.checkName(newName);
        if (store.exists(newName) || Files.exists(store.dir(newName))) {
            throw new IOException("An instance named " + newName + " already exists");
        }
        Instance copy = Json.GSON.fromJson(Json.GSON.toJson(source), Instance.class);
        copy.name = newName;
        copy.playSeconds = 0;
        copy.lastPlayed = null;
        if (copy.mods == null) copy.mods = new ArrayList<>();

        Path target = store.dir(newName);
        Path temp = target.resolveSibling("." + newName + ".copy-" + UUID.randomUUID().toString().substring(0, 8));
        try {
            Path from = store.gameDir(source);
            Path to = temp.resolve("minecraft");
            Files.createDirectories(to);
            if (Files.isDirectory(from)) copyTree(from, to, includeWorlds);
            Files.writeString(temp.resolve("instance.json"), Json.GSON.toJson(copy), java.nio.charset.StandardCharsets.UTF_8);
            Files.move(temp, target);
        } catch (IOException | RuntimeException e) {
            deleteTree(temp);
            throw e;
        }
        return store.load(newName);
    }

    /** Copies regular files and folders; symbolic links are not followed or copied. */
    private static void copyTree(Path from, Path to, boolean includeWorlds) throws IOException {
        Files.walkFileTree(from, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                if (!dir.equals(from)) {
                    if (attrs.isSymbolicLink()) return FileVisitResult.SKIP_SUBTREE;
                    Path rel = from.relativize(dir);
                    if (rel.getNameCount() == 1) {
                        String top = rel.toString();
                        if (SKIPPED.contains(top) || (!includeWorlds && top.equals(WORLDS))) return FileVisitResult.SKIP_SUBTREE;
                    }
                }
                Files.createDirectories(to.resolve(from.relativize(dir).toString()));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                if (!attrs.isRegularFile()) return FileVisitResult.CONTINUE;
                String name = file.getFileName().toString();
                // A running game's world lock and the launcher's own temporary files are not worth copying.
                if (name.equals("session.lock") || name.endsWith(".ff777tmp") || name.endsWith(".part")) return FileVisitResult.CONTINUE;
                Files.copy(file, to.resolve(from.relativize(file).toString()), StandardCopyOption.COPY_ATTRIBUTES,
                        LinkOption.NOFOLLOW_LINKS);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static void deleteTree(Path dir) {
        if (!Files.exists(dir, LinkOption.NOFOLLOW_LINKS)) return;
        try (var walk = Files.walk(dir)) {
            for (Path p : (Iterable<Path>) walk.sorted(Comparator.reverseOrder())::iterator) Files.deleteIfExists(p);
        } catch (IOException ignored) {
            // Best effort: a leftover hidden folder is ignored by the instance list.
        }
    }

    // ---- settings ----------------------------------------------------------------------------------------------

    /** What a settings copy did, per part: true when something was copied, false when the source had nothing. */
    public record Result(Map<Part, Boolean> copied, int keysTranslated, int keysDropped) {
    }

    /**
     * Copies the chosen parts from {@code from} into {@code to}. A replaced file is kept once as
     * {@code <name>.ff777-bak} so the change can be undone by hand.
     */
    public static Result copySettings(InstanceStore store, Instance from, Instance to, Set<Part> parts) throws IOException {
        if (from.name.equals(to.name)) throw new IllegalArgumentException("Source and target are the same instance");
        Path src = store.gameDir(from);
        Path dst = store.gameDir(to);
        Map<Part, Boolean> copied = new HashMap<>();
        int[] keys = {0, 0};
        for (Part part : EnumSet.copyOf(parts)) {
            switch (part) {
                case OPTIONS -> copied.put(part, copyOptions(src.resolve("options.txt"), dst.resolve("options.txt"),
                        legacyOptions(from.gameVersion), legacyOptions(to.gameVersion), keys));
                case FF777 -> copied.put(part, copyFile(src.resolve(FF777_CONFIG), dst.resolve(FF777_CONFIG)));
                case SERVERS -> copied.put(part, copyFile(src.resolve("servers.dat"), dst.resolve("servers.dat")));
            }
        }
        return new Result(Map.copyOf(copied), keys[0], keys[1]);
    }

    /** Versions before 1.13 store key bindings as LWJGL 2 key codes; 1.13 and newer use names like key.keyboard.w. */
    static boolean legacyOptions(String gameVersion) {
        return gameVersion != null && !GameVersions.atLeast(gameVersion, "1.13");
    }

    private static boolean copyFile(Path from, Path to) throws IOException {
        if (!Files.isRegularFile(from, LinkOption.NOFOLLOW_LINKS)) return false;
        Files.createDirectories(to.toAbsolutePath().getParent());
        keepBackup(to);
        Files.copy(from, to, StandardCopyOption.REPLACE_EXISTING);
        return true;
    }

    private static void keepBackup(Path file) throws IOException {
        if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            Files.copy(file, file.resolveSibling(file.getFileName() + ".ff777-bak"), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /**
     * Options that mean the same in every version. Between versions with different formats only these and the key
     * bindings are copied; everything else (graphics modes, chat settings that changed meaning) stays as it was.
     */
    static final Set<String> STABLE_OPTIONS = Set.of("fov", "gamma", "renderDistance", "guiScale", "maxFps",
            "mouseSensitivity", "invertYMouse", "bobView", "fullscreen", "enableVsync", "chatScale", "chatWidth",
            "chatOpacity", "chatColors", "chatLinks", "lang", "autoJump", "particles", "entityShadows");

    private static boolean copyOptions(Path from, Path to, boolean fromLegacy, boolean toLegacy, int[] keys) throws IOException {
        if (!Files.isRegularFile(from, LinkOption.NOFOLLOW_LINKS)) return false;
        OptionsFile source = OptionsFile.load(from);
        OptionsFile target = OptionsFile.load(to);
        mergeOptions(source, target, fromLegacy, toLegacy, keys);
        keepBackup(to);
        target.save(to);
        return true;
    }

    /** Applies {@code source} on top of {@code target} (see {@link #STABLE_OPTIONS}). */
    static void mergeOptions(OptionsFile source, OptionsFile target, boolean fromLegacy, boolean toLegacy, int[] keys) {
        boolean sameFormat = fromLegacy == toLegacy;
        for (String key : source.keys()) {
            // The data version tells the game how to upgrade the file; it must stay the target's own.
            if (key.equals("version")) continue;
            String value = source.get(key);
            if (sameFormat) {
                target.set(key, value);
            } else if (key.startsWith("key_")) {
                String translated = fromLegacy ? KeyNames.toModern(value) : KeyNames.toLegacy(value);
                if (translated != null) {
                    target.set(key, translated);
                    keys[0]++;
                } else {
                    keys[1]++;
                }
            } else if (key.startsWith("soundCategory_")) {
                target.set(key, value);
            } else if (STABLE_OPTIONS.contains(key)) {
                if (key.equals("lang")) value = toLegacy ? legacyLang(value) : value.toLowerCase(Locale.ROOT);
                target.set(key, value);
            }
        }
    }

    /** {@code ko_kr} → {@code ko_KR}: versions before 1.11 write the region in capitals. */
    static String legacyLang(String lang) {
        int u = lang.indexOf('_');
        return u < 0 ? lang : lang.substring(0, u).toLowerCase(Locale.ROOT) + "_" + lang.substring(u + 1).toUpperCase(Locale.ROOT);
    }

    /** Key code tables: LWJGL 2 numbers (before 1.13) and the names 1.13 and newer write. */
    static final class KeyNames {
        private static final Map<Integer, String> TO_MODERN = new HashMap<>();
        private static final Map<String, Integer> TO_LEGACY = new HashMap<>();

        static {
            String letters = "QWERTYUIOP";
            for (int i = 0; i < letters.length(); i++) put(16 + i, letter(letters.charAt(i)));
            String row2 = "ASDFGHJKL";
            for (int i = 0; i < row2.length(); i++) put(30 + i, letter(row2.charAt(i)));
            String row3 = "ZXCVBNM";
            for (int i = 0; i < row3.length(); i++) put(44 + i, letter(row3.charAt(i)));
            for (int i = 1; i <= 9; i++) put(1 + i, "key.keyboard." + i);
            put(11, "key.keyboard.0");
            for (int i = 1; i <= 10; i++) put(58 + i, "key.keyboard.f" + i);
            put(87, "key.keyboard.f11");
            put(88, "key.keyboard.f12");
            put(1, "key.keyboard.escape");
            put(12, "key.keyboard.minus");
            put(13, "key.keyboard.equal");
            put(14, "key.keyboard.backspace");
            put(15, "key.keyboard.tab");
            put(26, "key.keyboard.left.bracket");
            put(27, "key.keyboard.right.bracket");
            put(28, "key.keyboard.enter");
            put(29, "key.keyboard.left.control");
            put(39, "key.keyboard.semicolon");
            put(40, "key.keyboard.apostrophe");
            put(41, "key.keyboard.grave.accent");
            put(42, "key.keyboard.left.shift");
            put(43, "key.keyboard.backslash");
            put(51, "key.keyboard.comma");
            put(52, "key.keyboard.period");
            put(53, "key.keyboard.slash");
            put(54, "key.keyboard.right.shift");
            put(55, "key.keyboard.keypad.multiply");
            put(56, "key.keyboard.left.alt");
            put(57, "key.keyboard.space");
            put(58, "key.keyboard.caps.lock");
            put(71, "key.keyboard.keypad.7");
            put(72, "key.keyboard.keypad.8");
            put(73, "key.keyboard.keypad.9");
            put(74, "key.keyboard.keypad.subtract");
            put(75, "key.keyboard.keypad.4");
            put(76, "key.keyboard.keypad.5");
            put(77, "key.keyboard.keypad.6");
            put(78, "key.keyboard.keypad.add");
            put(79, "key.keyboard.keypad.1");
            put(80, "key.keyboard.keypad.2");
            put(81, "key.keyboard.keypad.3");
            put(82, "key.keyboard.keypad.0");
            put(83, "key.keyboard.keypad.decimal");
            put(156, "key.keyboard.keypad.enter");
            put(157, "key.keyboard.right.control");
            put(181, "key.keyboard.keypad.divide");
            put(184, "key.keyboard.right.alt");
            put(199, "key.keyboard.home");
            put(200, "key.keyboard.up");
            put(201, "key.keyboard.page.up");
            put(203, "key.keyboard.left");
            put(205, "key.keyboard.right");
            put(207, "key.keyboard.end");
            put(208, "key.keyboard.down");
            put(209, "key.keyboard.page.down");
            put(210, "key.keyboard.insert");
            put(211, "key.keyboard.delete");
            put(0, "key.keyboard.unknown");
            // Mouse buttons: LWJGL 2 stored them as button - 100.
            put(-100, "key.mouse.left");
            put(-99, "key.mouse.right");
            put(-98, "key.mouse.middle");
            for (int b = 4; b <= 8; b++) put(-101 + b, "key.mouse." + b);
        }

        private static String letter(char c) {
            return "key.keyboard." + Character.toLowerCase(c);
        }

        private static void put(int code, String name) {
            TO_MODERN.put(code, name);
            TO_LEGACY.put(name, code);
        }

        /** {@code 17} → {@code key.keyboard.w}; null for a code with no known name. */
        static String toModern(String legacy) {
            try {
                return TO_MODERN.get(Integer.parseInt(legacy.trim()));
            } catch (NumberFormatException e) {
                return null;
            }
        }

        /** {@code key.keyboard.w} → {@code 17}; null for a key 1.12 and older cannot store. */
        static String toLegacy(String modern) {
            // 1.13 to 1.15 sometimes stored a modifier after the key ("key.keyboard.f3:SHIFT"); the key alone counts.
            Integer code = TO_LEGACY.get(modern.trim().split(":", 2)[0]);
            return code == null ? null : String.valueOf(code);
        }
    }

    /** Lists the parts that have something to copy in {@code from}. */
    public static List<Part> available(InstanceStore store, Instance from) {
        Path src = store.gameDir(from);
        List<Part> out = new ArrayList<>();
        if (Files.isRegularFile(src.resolve("options.txt"))) out.add(Part.OPTIONS);
        if (Files.isRegularFile(src.resolve(FF777_CONFIG))) out.add(Part.FF777);
        if (Files.isRegularFile(src.resolve("servers.dat"))) out.add(Part.SERVERS);
        return out;
    }
}

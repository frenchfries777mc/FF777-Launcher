package dev.ff777.launcher.instance;

import dev.ff777.launcher.LauncherHome;
import dev.ff777.launcher.perf.OptionsFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InstanceCopierTest {
    @TempDir
    Path dir;

    private InstanceStore store;

    private Instance make(String name, String version) throws IOException {
        if (store == null) store = new InstanceStore(new LauncherHome(dir));
        Instance i = new Instance();
        i.name = name;
        i.gameVersion = version;
        i.versionId = version;
        i.loader = "fabric";
        i.playSeconds = 5000;
        i.lastPlayed = 123L;
        Instance.InstalledMod mod = new Instance.InstalledMod();
        mod.source = "modrinth";
        mod.projectId = "sodium";
        mod.fileName = "sodium.jar";
        i.mods.add(mod);
        store.save(i);
        Files.createDirectories(store.gameDir(i));
        return i;
    }

    private void write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }

    @Test
    void cloneCopiesSetupButNotLogsBackupsOrCaches() throws IOException {
        Instance src = make("Main", "1.20.4");
        Path game = store.gameDir(src);
        write(game.resolve("mods/sodium.jar"), "jar");
        write(game.resolve("options.txt"), "fov:0.5\n");
        write(game.resolve("config/ff777client.json"), "{}");
        write(game.resolve("saves/World/level.dat"), "lvl");
        write(game.resolve("saves/World/session.lock"), "lock");
        write(game.resolve("logs/latest.log"), "log");
        write(game.resolve("crash-reports/c.txt"), "crash");
        write(game.resolve(".fabric/cache"), "x");
        write(game.resolve(".mixin.out/x"), "x");
        write(game.resolve("backups/b.zip"), "x");
        write(game.resolve("config/logs/keep.txt"), "nested folders with a skipped name are kept");

        Instance copy = InstanceCopier.cloneInstance(store, src, "Main-copy", false);
        assertEquals("Main-copy", copy.name);
        assertEquals(0, copy.playSeconds);
        assertNull(copy.lastPlayed);
        assertEquals("1.20.4", copy.gameVersion);
        assertEquals("sodium", copy.mods.get(0).projectId);
        Path to = store.gameDir(copy);
        assertTrue(Files.isRegularFile(to.resolve("mods/sodium.jar")));
        assertTrue(Files.isRegularFile(to.resolve("options.txt")));
        assertTrue(Files.isRegularFile(to.resolve("config/ff777client.json")));
        assertTrue(Files.isRegularFile(to.resolve("config/logs/keep.txt")));
        for (String gone : List.of("saves", "logs", "crash-reports", ".fabric", ".mixin.out", "backups")) {
            assertFalse(Files.exists(to.resolve(gone)), gone);
        }
        assertEquals(5000, store.load("Main").playSeconds, "the source is unchanged");

        Instance withWorlds = InstanceCopier.cloneInstance(store, src, "Main-2", true);
        Path to2 = store.gameDir(withWorlds);
        assertTrue(Files.isRegularFile(to2.resolve("saves/World/level.dat")));
        assertFalse(Files.exists(to2.resolve("saves/World/session.lock")));

        assertThrows(IOException.class, () -> InstanceCopier.cloneInstance(store, src, "Main-2", false));
        assertThrows(IllegalArgumentException.class, () -> InstanceCopier.cloneInstance(store, src, "../evil", false));
        try (var list = Files.list(dir.resolve("instances"))) {
            assertTrue(list.noneMatch(p -> p.getFileName().toString().startsWith(".")), "no temporary folder left");
        }
        assertEquals(List.of("Main", "Main-2", "Main-copy"), store.names());
    }

    @Test
    void settingsCopyBetweenSameFormatTakesEverythingButTheDataVersion() throws IOException {
        Instance a = make("A", "1.20.4");
        Instance b = make("B", "26.3");
        write(store.gameDir(a).resolve("options.txt"), "version:3700\nfov:0.25\nkey_key.forward:key.keyboard.z\ngraphicsMode:2\n");
        write(store.gameDir(b).resolve("options.txt"), "version:4500\nfov:0.0\nonlyInB:true\n");
        write(store.gameDir(a).resolve("servers.dat"), "nbt");
        InstanceCopier.Result r = InstanceCopier.copySettings(store, a, b, EnumSet.of(InstanceCopier.Part.OPTIONS,
                InstanceCopier.Part.SERVERS, InstanceCopier.Part.FF777));
        OptionsFile out = OptionsFile.load(store.gameDir(b).resolve("options.txt"));
        assertEquals("4500", out.get("version"));
        assertEquals("0.25", out.get("fov"));
        assertEquals("key.keyboard.z", out.get("key_key.forward"));
        assertEquals("2", out.get("graphicsMode"));
        assertEquals("true", out.get("onlyInB"));
        assertEquals("nbt", Files.readString(store.gameDir(b).resolve("servers.dat")));
        assertEquals(Boolean.TRUE, r.copied().get(InstanceCopier.Part.OPTIONS));
        assertEquals(Boolean.FALSE, r.copied().get(InstanceCopier.Part.FF777), "A has no FF777 settings");
        assertTrue(Files.readString(store.gameDir(b).resolve("options.txt.ff777-bak")).contains("onlyInB"));
        assertEquals(List.of(InstanceCopier.Part.OPTIONS, InstanceCopier.Part.SERVERS), InstanceCopier.available(store, a));
        assertThrows(IllegalArgumentException.class, () -> InstanceCopier.copySettings(store, a, a, EnumSet.of(InstanceCopier.Part.OPTIONS)));
    }

    @Test
    void keyBindingsAreTranslatedAcrossThe113Change() throws IOException {
        Instance modern = make("Modern", "1.20.4");
        Instance legacy = make("Legacy", "1.8.9");
        write(store.gameDir(modern).resolve("options.txt"), String.join("\n",
                "version:3700", "lang:ko_kr", "fov:0.5", "graphicsMode:2", "soundCategory_master:0.5",
                "key_key.forward:key.keyboard.e", "key_key.attack:key.mouse.left", "key_key.sprint:key.keyboard.left.control",
                "key_key.drop:key.keyboard.world.1", "key_key.ff777client.menu:key.keyboard.right.shift") + "\n");
        InstanceCopier.Result r = InstanceCopier.copySettings(store, modern, legacy, EnumSet.of(InstanceCopier.Part.OPTIONS));
        OptionsFile out = OptionsFile.load(store.gameDir(legacy).resolve("options.txt"));
        assertEquals("ko_KR", out.get("lang"));
        assertEquals("0.5", out.get("fov"));
        assertEquals("0.5", out.get("soundCategory_master"));
        assertNull(out.get("graphicsMode"), "options whose meaning changed are not copied across formats");
        assertNull(out.get("version"));
        assertEquals("18", out.get("key_key.forward"));
        assertEquals("-100", out.get("key_key.attack"));
        assertEquals("29", out.get("key_key.sprint"));
        assertEquals("54", out.get("key_key.ff777client.menu"));
        assertNull(out.get("key_key.drop"), "a key 1.8.9 cannot store is left as it was");
        assertEquals(4, r.keysTranslated());
        assertEquals(1, r.keysDropped());

        // And back: legacy codes become names.
        write(store.gameDir(legacy).resolve("options.txt"), "lang:en_US\nkey_key.jump:57\nkey_key.use:-99\nkey_key.chat:20\n");
        InstanceCopier.copySettings(store, legacy, modern, EnumSet.of(InstanceCopier.Part.OPTIONS));
        OptionsFile back = OptionsFile.load(store.gameDir(modern).resolve("options.txt"));
        assertEquals("en_us", back.get("lang"));
        assertEquals("key.keyboard.space", back.get("key_key.jump"));
        assertEquals("key.mouse.right", back.get("key_key.use"));
        assertEquals("key.keyboard.t", back.get("key_key.chat"));
        assertEquals("3700", back.get("version"));
    }

    @Test
    void keyTables() {
        assertEquals("key.keyboard.w", InstanceCopier.KeyNames.toModern("17"));
        assertEquals("key.keyboard.f5", InstanceCopier.KeyNames.toModern("63"));
        assertEquals("key.mouse.4", InstanceCopier.KeyNames.toModern("-97"));
        assertNull(InstanceCopier.KeyNames.toModern("x"));
        assertEquals("61", InstanceCopier.KeyNames.toLegacy("key.keyboard.f3:SHIFT"));
        assertTrue(InstanceCopier.legacyOptions("1.12.2"));
        assertFalse(InstanceCopier.legacyOptions("1.13"));
        assertFalse(InstanceCopier.legacyOptions("24w14a"));
    }
}

package dev.ff777.launcher.instance;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldBackupsTest {
    @TempDir
    Path root;

    private Path world(String name, long modified) throws IOException {
        Path w = root.resolve("game/saves").resolve(name);
        Files.createDirectories(w.resolve("region"));
        Files.writeString(w.resolve("level.dat"), "level");
        Files.writeString(w.resolve("region/r.0.0.mca"), "chunks");
        Files.writeString(w.resolve("session.lock"), "lock");
        try (var walk = Files.walk(w)) {
            for (Path p : (Iterable<Path>) walk::iterator) Files.setLastModifiedTime(p, FileTime.fromMillis(modified));
        }
        return w;
    }

    @Test
    void onlyChangedWorldsAreFound() throws IOException {
        world("Old", 1_000);
        world("New world", 50_000);
        Files.createDirectories(root.resolve("game/saves/not a world"));
        List<Path> changed = WorldBackups.changedWorlds(root.resolve("game"), 10_000);
        assertEquals(1, changed.size());
        assertEquals("New world", changed.get(0).getFileName().toString());
    }

    @Test
    void backupPruneAndRestore() throws IOException {
        Path w = world("My World!", 5_000);
        Path backups = root.resolve("backups");
        for (int i = 0; i < 4; i++) WorldBackups.backup(w, backups, 1_700_000_000_000L + i * 1000L);
        List<WorldBackups.Backup> all = WorldBackups.list(backups);
        assertEquals(4, all.size());
        assertEquals("My World!", all.get(0).world());
        assertTrue(all.get(0).time() > all.get(1).time());

        assertEquals(2, WorldBackups.prune(backups, all.get(0).key(), 2));
        assertEquals(2, WorldBackups.list(backups).size());

        Path saves = root.resolve("game/saves");
        Path restored = WorldBackups.restore(WorldBackups.list(backups).get(0), saves, "(restored)", "(restored)");
        assertEquals("My World! (restored)", restored.getFileName().toString());
        assertEquals("chunks", Files.readString(restored.resolve("region/r.0.0.mca")));
        assertFalse(Files.exists(restored.resolve("session.lock")));
        // A second restore never overwrites the first.
        Path again = WorldBackups.restore(WorldBackups.list(backups).get(0), saves, "(restored)", "(restored)");
        assertEquals("My World! (restored) 2", again.getFileName().toString());
        assertEquals("level", Files.readString(w.resolve("level.dat")));
    }

    @Test
    void worldsWithSimilarNamesKeepSeparateBackups() throws IOException {
        // Both names turn into "my_world"; pruning one must not delete the other's backups.
        Path a = world("my world", 5_000);
        Path b = world("my+world", 5_000);
        Path backups = root.resolve("backups");
        WorldBackups.Backup first = WorldBackups.backup(a, backups, 1_700_000_000_000L);
        WorldBackups.backup(b, backups, 1_700_000_001_000L);
        WorldBackups.backup(b, backups, 1_700_000_002_000L);
        assertTrue(!first.key().equals(WorldBackups.key("my+world")));
        WorldBackups.prune(backups, WorldBackups.key("my+world"), 1);
        List<WorldBackups.Backup> left = WorldBackups.list(backups);
        assertEquals(2, left.size());
        assertTrue(left.stream().anyMatch(x -> x.key().equals(first.key())));
    }

    @Test
    void restoreRefusesEntriesOutsideTheWorld() throws IOException {
        Path backups = root.resolve("backups");
        Files.createDirectories(backups);
        Path bad = backups.resolve("evil__20240101-000000.zip");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(bad))) {
            zip.putNextEntry(new ZipEntry("evil/level.dat"));
            zip.write(1);
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry("evil/../../escaped.txt"));
            zip.write(1);
            zip.closeEntry();
        }
        WorldBackups.Backup backup = WorldBackups.list(backups).get(0);
        assertThrows(IOException.class, () -> WorldBackups.restore(backup, root.resolve("game/saves"), "(r)", "(r)"));
        assertFalse(Files.exists(root.resolve("game/escaped.txt")));
        assertFalse(Files.exists(root.resolve("escaped.txt")));
        try (var left = Files.list(root.resolve("game/saves"))) {
            assertEquals(0, left.count());
        }
    }
}

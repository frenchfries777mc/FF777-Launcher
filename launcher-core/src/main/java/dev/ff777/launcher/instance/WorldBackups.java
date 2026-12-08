package dev.ff777.launcher.instance;

import dev.ff777.launcher.util.SafePaths;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Zip copies of single-player worlds, kept next to the instance in {@code backups/}. A backup holds one world folder;
 * restoring always unpacks into a new folder, so a backup never overwrites a world.
 */
public final class WorldBackups {
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.ROOT);
    private static final String SEPARATOR = "__";
    /** Refuse to unpack more than this (a world bigger than 8 GiB is not something to restore by surprise). */
    private static final long MAX_RESTORE_BYTES = 8L << 30;

    /** One backup file. {@code world} is the folder name inside the zip. */
    public record Backup(Path file, String key, String world, long time, long size) {
    }

    private WorldBackups() {
    }

    /** World folders (with a {@code level.dat}) in which any file changed after {@code since} (epoch ms). */
    public static List<Path> changedWorlds(Path gameDir, long since) throws IOException {
        List<Path> out = new ArrayList<>();
        Path saves = gameDir.resolve("saves");
        if (!Files.isDirectory(saves)) return out;
        try (var worlds = Files.list(saves)) {
            for (Path world : (Iterable<Path>) worlds::iterator) {
                if (Files.isDirectory(world) && Files.isRegularFile(world.resolve("level.dat")) && newest(world) > since) {
                    out.add(world);
                }
            }
        }
        out.sort(Comparator.comparing(p -> p.getFileName().toString()));
        return out;
    }

    private static long newest(Path dir) throws IOException {
        long[] max = {0};
        Files.walkFileTree(dir, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                max[0] = Math.max(max[0], attrs.lastModifiedTime().toMillis());
                return FileVisitResult.CONTINUE;
            }
        });
        return max[0];
    }

    /**
     * File-name-safe key of a world folder name. World names may use any character, so the readable part alone could
     * be the same for two worlds ("새 세계" and "내 세계" both become "_ __"); a short hash of the full name keeps
     * their backups apart, so pruning one world never deletes another's backups.
     */
    static String key(String worldName) {
        String k = worldName.replaceAll("[^A-Za-z0-9._-]", "_");
        if (k.length() > 40) k = k.substring(0, 40);
        if (k.isEmpty()) k = "world";
        String hash = dev.ff777.launcher.util.Hashing.sha1Hex(worldName.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return k + "-" + hash.substring(0, 8);
    }

    /** Zips {@code world} into {@code backupsDir}. The game's lock file is left out. */
    public static Backup backup(Path world, Path backupsDir, long now) throws IOException {
        Files.createDirectories(backupsDir);
        String worldName = world.getFileName().toString();
        String key = key(worldName);
        String stamp = STAMP.format(LocalDateTime.ofInstant(Instant.ofEpochMilli(now), ZoneId.systemDefault()));
        Path target = backupsDir.resolve(key + SEPARATOR + stamp + ".zip");
        Path temp = backupsDir.resolve(target.getFileName() + ".part");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(temp))) {
            Files.walkFileTree(world, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    if (file.getFileName().toString().equals("session.lock")) return FileVisitResult.CONTINUE;
                    String name = worldName + "/" + world.relativize(file).toString().replace('\\', '/');
                    ZipEntry entry = new ZipEntry(name);
                    entry.setTime(attrs.lastModifiedTime().toMillis());
                    zip.putNextEntry(entry);
                    try {
                        Files.copy(file, zip);
                    } catch (IOException e) {
                        // A file the game still writes (or one locked by another program) is skipped, not fatal.
                    }
                    zip.closeEntry();
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            Files.deleteIfExists(temp);
            throw e;
        }
        Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        return new Backup(target, key, worldName, now, Files.size(target));
    }

    /** Deletes the oldest backups of one world so that at most {@code keep} remain. */
    public static int prune(Path backupsDir, String key, int keep) throws IOException {
        List<Backup> mine = new ArrayList<>();
        for (Backup b : list(backupsDir)) {
            if (b.key().equals(key)) mine.add(b);
        }
        int removed = 0;
        for (int i = Math.max(0, keep); i < mine.size(); i++) {
            Files.deleteIfExists(mine.get(i).file());
            removed++;
        }
        return removed;
    }

    /** All backups, newest first. */
    public static List<Backup> list(Path backupsDir) throws IOException {
        List<Backup> out = new ArrayList<>();
        if (!Files.isDirectory(backupsDir)) return out;
        try (var files = Files.list(backupsDir)) {
            for (Path f : (Iterable<Path>) files::iterator) {
                String name = f.getFileName().toString();
                int sep = name.lastIndexOf(SEPARATOR);
                if (!name.endsWith(".zip") || sep <= 0) continue;
                String stamp = name.substring(sep + SEPARATOR.length(), name.length() - 4);
                long time;
                try {
                    time = LocalDateTime.parse(stamp, STAMP).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
                } catch (RuntimeException e) {
                    continue;
                }
                String key = name.substring(0, sep);
                out.add(new Backup(f, key, worldName(f, key), time, Files.size(f)));
            }
        }
        out.sort(Comparator.comparingLong(Backup::time).reversed());
        return out;
    }

    private static String worldName(Path zipFile, String fallback) {
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(zipFile))) {
            ZipEntry e = in.getNextEntry();
            if (e != null) {
                int slash = e.getName().indexOf('/');
                if (slash > 0) return e.getName().substring(0, slash);
            }
        } catch (IOException ignored) {
            // Show the file name instead.
        }
        return fallback;
    }

    /**
     * Unpacks a backup into a new folder in {@code savesDir} named after the world and {@code suffix}, numbered if
     * that name is taken. Returns the new world folder.
     */
    public static Path restore(Backup backup, Path savesDir, String suffix, String asciiSuffix) throws IOException {
        Files.createDirectories(savesDir);
        Path target;
        try {
            target = freeName(savesDir, backup.world() + " " + suffix);
        } catch (java.nio.file.InvalidPathException e) {
            // The file system cannot store these characters (e.g. Linux with a non-UTF-8 locale): use plain letters.
            target = freeName(savesDir, (backup.world() + " " + asciiSuffix).replaceAll("[^\\x20-\\x7E]", "_"));
        }
        Path temp = savesDir.resolve(".ff777-restore-" + System.nanoTime());
        long written = 0;
        String prefix = backup.world() + "/";
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(backup.file()))) {
            ZipEntry e;
            byte[] buffer = new byte[65536];
            while ((e = in.getNextEntry()) != null) {
                if (e.isDirectory()) continue;
                String name = e.getName();
                if (!name.startsWith(prefix)) throw new IOException("Unexpected entry in backup: " + name);
                Path out = SafePaths.resolveInside(temp, name.substring(prefix.length()));
                Files.createDirectories(out.getParent());
                try (OutputStream os = Files.newOutputStream(out)) {
                    int n;
                    while ((n = in.read(buffer)) > 0) {
                        written += n;
                        if (written > MAX_RESTORE_BYTES) throw new IOException("Backup is too large to restore");
                        os.write(buffer, 0, n);
                    }
                }
            }
            if (!Files.isRegularFile(temp.resolve("level.dat"))) throw new IOException("Backup has no level.dat");
            Files.move(temp, target);
        } catch (IOException e) {
            deleteTree(temp);
            throw e;
        }
        return target;
    }

    private static Path freeName(Path savesDir, String base) throws IOException {
        String clean = base.replaceAll("[\\\\/:*?\"<>|]", "_").strip();
        Path target = savesDir.resolve(SafePaths.fileName(clean));
        for (int n = 2; Files.exists(target); n++) target = savesDir.resolve(SafePaths.fileName(clean + " " + n));
        return target;
    }

    private static void deleteTree(Path dir) throws IOException {
        if (!Files.exists(dir)) return;
        try (var walk = Files.walk(dir)) {
            for (Path p : (Iterable<Path>) walk.sorted(Comparator.reverseOrder())::iterator) Files.deleteIfExists(p);
        }
    }
}

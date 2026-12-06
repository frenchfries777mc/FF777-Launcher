package dev.ff777.launcher.app;

import dev.ff777.launcher.util.SafePaths;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/** FF777 mod builds shipped inside the launcher jar, one per supported Minecraft version. */
public final class BundledMods {
    private static final String BASE = "/dev/ff777/launcher/app/mods/";
    private static final Properties INDEX = new Properties();

    static {
        try (InputStream in = BundledMods.class.getResourceAsStream(BASE + "index.properties")) {
            if (in != null) INDEX.load(in);
        } catch (IOException ignored) {
            // No bundled mods in this build.
        }
    }

    private BundledMods() {
    }

    public static boolean supports(String gameVersion) {
        return gameVersion != null && INDEX.getProperty(gameVersion) != null;
    }

    /** Copies the FF777 mod for this version to {@code cacheDir} and returns it, or null when there is none. */
    public static Path extract(String gameVersion, Path cacheDir) throws IOException {
        String file = gameVersion == null ? null : INDEX.getProperty(gameVersion);
        if (file == null) return null;
        SafePaths.fileName(file);
        try (InputStream in = BundledMods.class.getResourceAsStream(BASE + file)) {
            if (in == null) return null;
            Files.createDirectories(cacheDir);
            Path target = cacheDir.resolve(file);
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            return target;
        }
    }
}

package dev.ff777.launcher.util;

import java.io.IOException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

/**
 * Guards against paths from downloaded data (zip entries, manifests, mod file names) escaping the folder they are
 * meant for ("zip slip"). Everything written from remote data goes through here.
 */
public final class SafePaths {
    private SafePaths() {
    }

    public static Path resolveInside(Path base, String relative) throws IOException {
        if (relative == null || relative.isEmpty() || relative.indexOf('\0') >= 0) {
            throw new IOException("Refusing empty or invalid path");
        }
        String normalizedName = relative.replace('\\', '/');
        if (normalizedName.startsWith("/") || normalizedName.matches("^[A-Za-z]:.*")) {
            throw new IOException("Refusing absolute path: " + relative);
        }
        Path root = base.toAbsolutePath().normalize();
        Path resolved;
        try {
            resolved = root.resolve(normalizedName).normalize();
        } catch (InvalidPathException e) {
            throw new IOException("Refusing invalid path: " + relative, e);
        }
        if (!resolved.startsWith(root) || resolved.equals(root)) {
            throw new IOException("Refusing path outside " + root + ": " + relative);
        }
        return resolved;
    }

    /** A single file name, without any directory part. */
    public static String fileName(String name) throws IOException {
        if (name == null || name.isEmpty() || name.contains("/") || name.contains("\\") || name.equals(".")
                || name.equals("..") || name.indexOf('\0') >= 0 || name.contains(":")) {
            throw new IOException("Refusing file name: " + name);
        }
        return name;
    }
}

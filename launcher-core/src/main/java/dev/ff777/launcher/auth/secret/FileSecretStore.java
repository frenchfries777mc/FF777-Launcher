package dev.ff777.launcher.auth.secret;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/**
 * Last resort when the computer has no keyring: one file per secret, readable only by the current user (mode 600
 * in a 700 folder). Anyone who can read the user's files can read these, which the launcher tells the player.
 */
public final class FileSecretStore implements SecretStore {
    static final String ID = "file";
    private static final Set<PosixFilePermission> DIR = PosixFilePermissions.fromString("rwx------");
    private static final Set<PosixFilePermission> FILE = PosixFilePermissions.fromString("rw-------");

    private final Path dir;

    public FileSecretStore(Path dir) {
        this.dir = dir;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public boolean secure() {
        return false;
    }

    @Override
    public Optional<String> get(String key) throws IOException {
        Path file = dir.resolve(KeyNames.fileName(key) + ".secret");
        if (!Files.isRegularFile(file)) return Optional.empty();
        return Optional.of(Files.readString(file, StandardCharsets.UTF_8).trim());
    }

    @Override
    public void put(String key, String secret) throws IOException {
        createPrivateDir(dir);
        Path file = dir.resolve(KeyNames.fileName(key) + ".secret");
        Path temp = dir.resolve(KeyNames.fileName(key) + ".secret.tmp");
        Files.deleteIfExists(temp);
        if (posix()) {
            Files.createFile(temp, PosixFilePermissions.asFileAttribute(FILE));
        } else {
            Files.createFile(temp);
        }
        Files.writeString(temp, secret, StandardCharsets.UTF_8, StandardOpenOption.TRUNCATE_EXISTING);
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    @Override
    public void delete(String key) throws IOException {
        Files.deleteIfExists(dir.resolve(KeyNames.fileName(key) + ".secret"));
    }

    static void createPrivateDir(Path dir) throws IOException {
        Files.createDirectories(dir);
        if (posix()) Files.setPosixFilePermissions(dir, EnumSet.copyOf(DIR));
    }

    private static boolean posix() {
        return FileSystems.getDefault().supportedFileAttributeViews().contains("posix");
    }
}

package dev.ff777.launcher.auth.secret;

import com.sun.jna.platform.win32.Crypt32Util;
import com.sun.jna.platform.win32.WinCrypt;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

/**
 * Windows Data Protection API: secrets are encrypted with a key tied to the signed-in Windows user, so the files
 * are useless on another account or computer. Uses the same protection as browsers' saved passwords.
 */
public final class WindowsDpapiStore implements SecretStore {
    static final String ID = "windows-dpapi";
    // Extra entropy makes the blobs specific to this launcher: other programs of the same user cannot decrypt
    // them by calling DPAPI without knowing it.
    private static final byte[] ENTROPY = "FF777 Launcher refresh token".getBytes(StandardCharsets.UTF_8);

    private final Path dir;

    public WindowsDpapiStore(Path dir) {
        this.dir = dir;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public boolean secure() {
        return true;
    }

    @Override
    public Optional<String> get(String key) throws IOException {
        Path file = dir.resolve(KeyNames.fileName(key) + ".dpapi");
        if (!Files.isRegularFile(file)) return Optional.empty();
        try {
            byte[] plain = Crypt32Util.cryptUnprotectData(Files.readAllBytes(file), ENTROPY, WinCrypt.CRYPTPROTECT_UI_FORBIDDEN, null);
            return Optional.of(new String(plain, StandardCharsets.UTF_8));
        } catch (RuntimeException e) {
            throw new IOException("The saved sign-in could not be decrypted on this Windows account", e);
        }
    }

    @Override
    public void put(String key, String secret) throws IOException {
        Files.createDirectories(dir);
        byte[] blob;
        try {
            blob = Crypt32Util.cryptProtectData(secret.getBytes(StandardCharsets.UTF_8), ENTROPY, WinCrypt.CRYPTPROTECT_UI_FORBIDDEN, "FF777 Launcher", null);
        } catch (RuntimeException e) {
            throw new IOException("Windows could not protect the sign-in", e);
        }
        Path file = dir.resolve(KeyNames.fileName(key) + ".dpapi");
        Path temp = dir.resolve(KeyNames.fileName(key) + ".dpapi.tmp");
        Files.write(temp, blob);
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    @Override
    public void delete(String key) throws IOException {
        Files.deleteIfExists(dir.resolve(KeyNames.fileName(key) + ".dpapi"));
    }
}

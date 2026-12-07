package dev.ff777.launcher.auth.secret;

import dev.ff777.launcher.util.OsInfo;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Where refresh tokens live. Each store keeps one secret per key; account details that are not secret are kept
 * separately in {@code accounts.json}.
 */
public interface SecretStore {

    /** Stable name saved with each account, so it is read back from the same place. */
    String id();

    /** False for the plain file fallback, which the launcher points out to the player. */
    boolean secure();

    Optional<String> get(String key) throws IOException;

    void put(String key, String secret) throws IOException;

    void delete(String key) throws IOException;

    /**
     * The best store this computer offers: DPAPI on Windows, the desktop keyring (Secret Service through
     * {@code secret-tool}) on Linux, otherwise a file only the current user can read.
     */
    static SecretStore detect(OsInfo os, Path secretsDir) {
        if (os.family == OsInfo.Family.WINDOWS) return new WindowsDpapiStore(secretsDir);
        if (os.family == OsInfo.Family.LINUX) {
            SecretToolStore keyring = SecretToolStore.ifAvailable();
            if (keyring != null) return keyring;
        }
        return new FileSecretStore(secretsDir);
    }

    /** Opens the store an account was saved with, or null if this computer cannot read it. */
    static SecretStore byId(String id, OsInfo os, Path secretsDir) {
        return switch (id) {
            case WindowsDpapiStore.ID -> os.family == OsInfo.Family.WINDOWS ? new WindowsDpapiStore(secretsDir) : null;
            case SecretToolStore.ID -> SecretToolStore.ifAvailable();
            case FileSecretStore.ID -> new FileSecretStore(secretsDir);
            default -> null;
        };
    }
}

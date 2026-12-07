package dev.ff777.launcher.launch;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Who the game runs as: a Microsoft account (see {@code AccountManager}) or, in development builds only, an
 * offline name (see {@code BuildInfo.devMode()}).
 */
public record Account(String name, UUID uuid, String accessToken, String userType, String xuid, String clientId) {
    private static final String NAME_PATTERN = "[A-Za-z0-9_]{3,16}";

    /** An offline account with the UUID vanilla servers in offline mode give that name. */
    public static Account offline(String name) {
        if (name == null || !name.matches(NAME_PATTERN)) {
            throw new IllegalArgumentException("Player names are 3-16 letters, digits or '_': " + name);
        }
        UUID uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
        return new Account(name, uuid, "0", "legacy", "0", "");
    }

    /** A signed-in Microsoft account with a Minecraft access token. */
    public static Account microsoft(String name, UUID uuid, String accessToken, String xuid, String clientId) {
        return new Account(name, uuid, accessToken, "msa", xuid, clientId);
    }

    public boolean offline() {
        return "legacy".equals(userType);
    }

    /** UUID without dashes, as the game arguments expect. */
    public String uuidString() {
        return uuid.toString().replace("-", "");
    }

    @Override
    public String toString() {
        return "Account[" + name + ", " + userType + "]";
    }
}

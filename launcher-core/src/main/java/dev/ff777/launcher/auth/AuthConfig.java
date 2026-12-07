package dev.ff777.launcher.auth;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Properties;

/**
 * Microsoft sign-in settings from {@code auth.properties}. The launcher is a public client: it has a client ID and
 * no client secret, because any secret shipped inside a desktop program can be read by anyone.
 */
public record AuthConfig(String clientId, String authority, String scope) {

    public static AuthConfig load() {
        Properties p = new Properties();
        try (InputStream in = AuthConfig.class.getResourceAsStream("/dev/ff777/launcher/auth.properties")) {
            if (in == null) throw new IllegalStateException("auth.properties is missing from the launcher");
            p.load(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String clientId = System.getenv("FF777_MS_CLIENT_ID");
        if (clientId == null || clientId.isBlank()) clientId = p.getProperty("ms.clientId", "").trim();
        if (!clientId.matches("[0-9a-fA-F-]{36}")) throw new IllegalStateException("No valid Microsoft client ID configured");
        return new AuthConfig(clientId, p.getProperty("ms.authority").trim(), p.getProperty("ms.scope").trim());
    }
}

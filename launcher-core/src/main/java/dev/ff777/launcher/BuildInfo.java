package dev.ff777.launcher;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/** Version of this launcher build, and whether it is a development build. */
public final class BuildInfo {
    public static final String VERSION;

    static {
        Properties p = new Properties();
        try (InputStream in = BuildInfo.class.getResourceAsStream("/dev/ff777/launcher/build.properties")) {
            if (in != null) p.load(in);
        } catch (IOException ignored) {
            // Fall through to the default.
        }
        VERSION = p.getProperty("version", "dev");
    }

    private BuildInfo() {
    }

    /**
     * Development mode unlocks offline accounts, which must never be reachable in release builds: the Microsoft
     * approval for the launcher assumes players sign in with an account that owns the game. Enabled with the
     * environment variable {@code FF777_DEV=1}.
     */
    public static boolean devMode() {
        return "1".equals(System.getenv("FF777_DEV"));
    }

    public static String userAgent() {
        return "FF777-Launcher/" + VERSION;
    }
}

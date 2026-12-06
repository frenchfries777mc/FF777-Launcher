package dev.ff777.launcher;

import dev.ff777.launcher.util.OsInfo;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * The launcher's data folder. Game files (versions, libraries, assets, Java runtimes) are shared by all instances;
 * each instance has its own game folder with its own mods, settings and worlds.
 *
 * <pre>
 * &lt;home&gt;/versions/&lt;id&gt;/&lt;id&gt;.json|.jar|natives/
 * &lt;home&gt;/libraries/...
 * &lt;home&gt;/assets/indexes|objects|virtual|log_configs
 * &lt;home&gt;/runtimes/&lt;component&gt;/&lt;platform&gt;/
 * &lt;home&gt;/instances/&lt;name&gt;/instance.json, minecraft/
 * &lt;home&gt;/cache/
 * </pre>
 */
public final class LauncherHome {
    public final Path root;

    public LauncherHome(Path root) {
        this.root = root.toAbsolutePath().normalize();
    }

    /** {@code FF777_HOME} if set, otherwise the usual per-user application data folder of the OS. */
    public static LauncherHome detect(OsInfo os) {
        String override = System.getenv("FF777_HOME");
        if (override != null && !override.isBlank()) return new LauncherHome(Paths.get(override));
        String userHome = System.getProperty("user.home");
        switch (os.family) {
            case WINDOWS: {
                String appData = System.getenv("APPDATA");
                Path base = appData != null && !appData.isBlank() ? Paths.get(appData) : Paths.get(userHome, "AppData", "Roaming");
                return new LauncherHome(base.resolve("FF777Launcher"));
            }
            case OSX:
                return new LauncherHome(Paths.get(userHome, "Library", "Application Support", "FF777Launcher"));
            default: {
                String xdg = System.getenv("XDG_DATA_HOME");
                Path base = xdg != null && !xdg.isBlank() ? Paths.get(xdg) : Paths.get(userHome, ".local", "share");
                return new LauncherHome(base.resolve("ff777-launcher"));
            }
        }
    }

    public Path versions() {
        return root.resolve("versions");
    }

    public Path libraries() {
        return root.resolve("libraries");
    }

    public Path assets() {
        return root.resolve("assets");
    }

    public Path runtimes() {
        return root.resolve("runtimes");
    }

    public Path instances() {
        return root.resolve("instances");
    }

    public Path cache() {
        return root.resolve("cache");
    }
}

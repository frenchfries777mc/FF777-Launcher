package dev.ff777.launcher.launch;

import com.google.gson.JsonObject;
import dev.ff777.launcher.LauncherHome;
import dev.ff777.launcher.install.GameInstaller;
import dev.ff777.launcher.util.OsInfo;
import dev.ff777.launcher.util.SafePaths;
import dev.ff777.launcher.version.Artifact;
import dev.ff777.launcher.version.Json;
import dev.ff777.launcher.version.Library;
import dev.ff777.launcher.version.ResolvedVersion;
import dev.ff777.launcher.version.RuleContext;
import dev.ff777.launcher.version.VersionResolver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Builds the {@code java ... mainClass ...} command for a resolved, installed version. */
public final class LaunchCommandBuilder {
    public static final String LAUNCHER_NAME = "ff777-launcher";
    private static final int DEFAULT_MEMORY_MB = 2048;

    private final LauncherHome home;
    private final OsInfo os;
    private final String launcherVersion;

    public LaunchCommandBuilder(LauncherHome home, OsInfo os, String launcherVersion) {
        this.home = home;
        this.os = os;
        this.launcherVersion = launcherVersion;
    }

    /**
     * @param gameDir     the instance's game folder (working directory)
     * @param memoryMb    maximum heap, or null for the version's default
     * @param logConfig   the version's log4j config file, or null
     */
    public LaunchCommand build(ResolvedVersion version, Path java, Path gameDir, Account account, Integer memoryMb,
                               Path logConfig, LaunchOptions options) throws IOException {
        VersionResolver resolver = new VersionResolver(home.versions());

        // Features decide which rule-guarded game arguments are used.
        Set<String> features = new HashSet<>();
        String host = null;
        String port = null;
        if (options.server != null && !options.server.isBlank()) {
            String server = options.server.trim();
            if (!server.matches("[A-Za-z0-9.\\-\\[\\]:]+")) throw new IllegalArgumentException("Bad server address: " + server);
            int colon = server.lastIndexOf(':');
            if (colon > 0 && !server.endsWith("]") && server.indexOf(':') == colon) {
                host = server.substring(0, colon);
                port = server.substring(colon + 1);
            } else {
                host = server;
                port = "25565";
            }
            if (Arguments.mentionsFeature(version.gameArguments, "is_quick_play_multiplayer")) {
                features.add("is_quick_play_multiplayer");
            }
        }
        if (options.width != null && options.height != null) features.add("has_custom_resolution");
        RuleContext ctx = new RuleContext(os, features);

        // Classpath: libraries, then the game jar.
        Set<String> classpath = new LinkedHashSet<>();
        for (Library library : version.libraries) {
            Artifact artifact = library.artifact();
            if (artifact == null) continue;
            Path jar = SafePaths.resolveInside(home.libraries(), artifact.path());
            if (!Files.isRegularFile(jar)) throw new IOException("Missing library " + library.name() + "; install the instance again");
            classpath.add(jar.toString());
        }
        Path clientJar = resolver.jarPath(version.rootId);
        if (!Files.isRegularFile(clientJar)) throw new IOException("Missing game jar " + clientJar + "; install the instance again");
        classpath.add(clientJar.toString());

        Path nativesDir = resolver.nativesDir(version.id);
        Files.createDirectories(nativesDir);
        Files.createDirectories(gameDir);

        String assetsId = version.assets != null ? version.assets : "legacy";
        Path assetsRoot = home.assets();
        Path gameAssets = assetsRoot;
        JsonObject index = null;
        if (version.assetIndex != null) {
            index = Json.read(SafePaths.resolveInside(home.assets().resolve("indexes"), Json.string(version.assetIndex, "id") + ".json"));
            if (Json.bool(index, "map_to_resources")) {
                // Before 1.6 the game reads sounds and other assets from <gameDir>/resources.
                gameAssets = gameDir.resolve("resources");
                JsonObject objects = Json.object(index, "objects");
                if (objects != null) GameInstaller.copyAssets(objects, home.assets().resolve("objects"), gameAssets);
            } else if (Json.bool(index, "virtual")) {
                gameAssets = home.assets().resolve("virtual").resolve(Json.string(version.assetIndex, "id"));
            }
        }

        Map<String, String> values = new HashMap<>();
        values.put("auth_player_name", account.name());
        values.put("auth_uuid", account.uuidString());
        values.put("auth_access_token", account.accessToken());
        values.put("auth_session", "-".equals(account.accessToken()) || "0".equals(account.accessToken())
                ? "-" : "token:" + account.accessToken() + ":" + account.uuidString());
        values.put("auth_xuid", account.xuid());
        values.put("clientid", account.clientId());
        values.put("user_type", account.userType());
        values.put("user_properties", "{}");
        values.put("version_name", version.id);
        values.put("version_type", version.type);
        values.put("game_directory", gameDir.toString());
        values.put("assets_root", assetsRoot.toString());
        values.put("game_assets", gameAssets.toString());
        values.put("assets_index_name", assetsId);
        values.put("natives_directory", nativesDir.toString());
        values.put("library_directory", home.libraries().toString());
        values.put("classpath_separator", os.classpathSeparator());
        values.put("classpath", String.join(os.classpathSeparator(), classpath));
        values.put("launcher_name", LAUNCHER_NAME);
        values.put("launcher_version", launcherVersion);
        if (options.width != null && options.height != null) {
            values.put("resolution_width", Integer.toString(options.width));
            values.put("resolution_height", Integer.toString(options.height));
        }
        if (host != null) values.put("quickPlayMultiplayer", host + ":" + port);

        List<String> command = new ArrayList<>();
        command.add(java.toString());

        // Memory and GC: the version's recommended defaults (26.x ships them), with the user's heap size on top.
        List<String> defaults = Arguments.evaluate(version.defaultUserJvm, ctx);
        Integer heap = options.memoryMb != null ? options.memoryMb : memoryMb;
        boolean hasDefaultHeap = defaults.stream().anyMatch(a -> a.startsWith("-Xmx"));
        for (String arg : defaults) {
            if (heap != null && (arg.startsWith("-Xmx") || arg.startsWith("-Xms"))) continue;
            command.add(arg);
        }
        if (heap != null) {
            command.add("-Xms" + Math.max(256, heap / 2) + "M");
            command.add("-Xmx" + heap + "M");
        } else if (!hasDefaultHeap) {
            command.add("-Xmx" + DEFAULT_MEMORY_MB + "M");
        }

        List<String> jvm = new ArrayList<>();
        if (version.modernArguments()) {
            jvm.addAll(Arguments.evaluate(version.jvmArguments, ctx));
        } else {
            // Old versions have no JVM arguments in their file; these are what the official launcher adds.
            jvm.add("-Djava.library.path=${natives_directory}");
            jvm.add("-Dminecraft.launcher.brand=${launcher_name}");
            jvm.add("-Dminecraft.launcher.version=${launcher_version}");
            jvm.addAll(Arguments.evaluate(version.jvmArguments, ctx));
            jvm.add("-cp");
            jvm.add("${classpath}");
        }
        for (String arg : jvm) command.add(Arguments.substitute(arg, values));

        // Mojang's log4j config also blocks the Log4Shell lookup on 1.7 - 1.18.
        if (logConfig != null && version.logging != null) {
            String logArg = Json.string(version.logging, "argument");
            if (logArg != null) command.add(logArg.replace("${path}", logConfig.toString()));
        }
        command.addAll(options.extraJvmArgs);

        command.add(version.mainClass);

        List<String> game = version.modernArguments()
                ? Arguments.evaluate(version.gameArguments, ctx)
                : Arguments.splitLegacy(version.legacyGameArguments);
        for (String arg : game) command.add(Arguments.substitute(arg, values));
        if (host != null && !features.contains("is_quick_play_multiplayer") && game.contains("--version")) {
            // 1.6 - 1.19: join a server with --server/--port.
            command.add("--server");
            command.add(host);
            command.add("--port");
            command.add(port);
        }
        command.addAll(options.extraGameArgs);

        return new LaunchCommand(command, gameDir, account.accessToken());
    }
}

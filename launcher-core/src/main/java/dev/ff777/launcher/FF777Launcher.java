package dev.ff777.launcher;

import dev.ff777.launcher.install.GameInstaller;
import dev.ff777.launcher.install.JavaRuntimeInstaller;
import dev.ff777.launcher.install.LoaderInstaller;
import dev.ff777.launcher.install.LoaderType;
import dev.ff777.launcher.instance.Instance;
import dev.ff777.launcher.instance.InstanceStore;
import dev.ff777.launcher.launch.Account;
import dev.ff777.launcher.launch.LaunchCommand;
import dev.ff777.launcher.launch.LaunchCommandBuilder;
import dev.ff777.launcher.launch.LaunchOptions;
import dev.ff777.launcher.mods.ContentManager;
import dev.ff777.launcher.mods.ModInstaller;
import dev.ff777.launcher.mods.ModrinthClient;
import dev.ff777.launcher.util.Downloader;
import dev.ff777.launcher.util.Http;
import dev.ff777.launcher.util.OsInfo;
import dev.ff777.launcher.util.ProgressListener;
import dev.ff777.launcher.version.ResolvedVersion;
import dev.ff777.launcher.version.RuleContext;
import dev.ff777.launcher.version.VersionManifest;
import dev.ff777.launcher.version.VersionResolver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/** The launcher's operations, shared by the CLI and (from M3) the GUI. */
public final class FF777Launcher {
    /** Installed by default on Fabric instances: performance (Sodium, Lithium), shaders (Iris), FF777's dependency. */
    public static final List<String> DEFAULT_MODS = List.of("sodium", "lithium", "iris", "fabric-api");

    public final LauncherHome home;
    public final OsInfo os;
    public final InstanceStore instances;
    private final Http http;

    /** The launcher's HTTP client (User-Agent, retries, verified downloads). */
    public Http http() {
        return http;
    }
    private final Downloader downloader;

    /** Parallel, hash-checked downloads (shared with installs). */
    public Downloader downloader() {
        return downloader;
    }

    public FF777Launcher(LauncherHome home, OsInfo os) {
        this.home = home;
        this.os = os;
        this.instances = new InstanceStore(home);
        this.http = new Http(BuildInfo.userAgent());
        this.downloader = new Downloader(http, 16);
    }

    /** Mods, shader packs and resource packs of instances, from Modrinth. */
    public ContentManager content() {
        return new ContentManager(instances, new ModrinthClient(http), downloader);
    }

    /** Client jar of an instance's Minecraft version (for option formats). */
    public Path clientJar(Instance instance) {
        return home.versions().resolve(instance.gameVersion).resolve(instance.gameVersion + ".jar");
    }

    public VersionManifest manifest() throws IOException {
        return VersionManifest.load(http, home.cache().resolve("version_manifest_v2.json"));
    }

    /** What to install. {@code mods == null} means the defaults for the chosen loader. */
    public static final class InstallRequest {
        public String name;
        public String gameVersion;
        /** {@code auto}, {@code none}, {@code fabric} or {@code legacy-fabric}. */
        public String loader = "auto";
        public String loaderVersion;
        public List<String> mods;
        public final List<Path> localMods = new ArrayList<>();
        /**
         * Mod jars that are only installed when the instance ends up with a mod loader, Fabric or Legacy Fabric
         * (e.g. the bundled FF777 mod, built for exactly that Minecraft version).
         */
        public final List<Path> loaderOnlyMods = new ArrayList<>();
        public Integer memoryMb;
    }

    /** Creates or updates an instance and downloads everything it needs, including Java. */
    public Instance install(InstallRequest request, ProgressListener progress) throws IOException {
        InstanceStore.checkName(request.name);
        Instance instance = instances.exists(request.name) ? instances.load(request.name) : new Instance();
        instance.name = request.name;
        if (request.gameVersion != null) instance.gameVersion = request.gameVersion;
        if (instance.gameVersion == null) throw new IllegalArgumentException("No Minecraft version given");
        if (request.memoryMb != null) instance.memoryMb = request.memoryMb;

        progress.stage("Reading version list");
        VersionManifest manifest = manifest();
        VersionManifest.Entry entry = manifest.find(instance.gameVersion);
        if (entry == null) throw new IOException("Unknown Minecraft version: " + instance.gameVersion);

        GameInstaller game = new GameInstaller(home, downloader, os);
        game.installVersionJson(entry);

        LoaderInstaller loaders = new LoaderInstaller(home, http);
        LoaderType loader;
        if (request.loader == null || request.loader.equals("auto")) {
            progress.stage("Choosing mod loader");
            loader = loaders.pickAutomatically(instance.gameVersion);
        } else {
            loader = LoaderType.byId(request.loader);
        }
        if (loader == LoaderType.NONE) {
            instance.loader = LoaderType.NONE.id;
            instance.loaderVersion = null;
            instance.versionId = instance.gameVersion;
        } else {
            String loaderVersion = request.loaderVersion != null ? request.loaderVersion
                    : loaders.latestLoader(loader, instance.gameVersion);
            if (loaderVersion == null) throw new IOException(loader.id + " does not support Minecraft " + instance.gameVersion);
            progress.stage("Installing " + loader.id + " " + loaderVersion);
            instance.versionId = loaders.install(loader, instance.gameVersion, loaderVersion);
            instance.loader = loader.id;
            instance.loaderVersion = loaderVersion;
        }

        ResolvedVersion version = new VersionResolver(home.versions()).resolve(instance.versionId, RuleContext.of(os));
        game.install(version, progress);

        if (instance.javaPath == null) {
            new JavaRuntimeInstaller(home, http, downloader, os).ensure(version.javaComponent(), progress);
        }

        Path modsDir = instances.modsDir(instance);
        Files.createDirectories(modsDir);
        List<String> mods = request.mods;
        if (mods == null) mods = loader == LoaderType.FABRIC ? DEFAULT_MODS : List.of();
        if (loader == LoaderType.LEGACY_FABRIC) {
            // Fabric API is a Fabric (1.14+) library; FF777's 1.8.9 build needs only the loader.
            mods = mods.stream().filter(m -> !m.equals("fabric-api")).toList();
        }
        if (!mods.isEmpty()) {
            if (loader != LoaderType.FABRIC) {
                progress.warn("Modrinth mods are only installed automatically on Fabric; skipped " + mods);
            } else {
                progress.stage("Finding mods on Modrinth");
                ModInstaller modInstaller = new ModInstaller(new ModrinthClient(http), downloader);
                var resolved = modInstaller.resolve(mods, instance.gameVersion, "fabric", progress);
                modInstaller.install(instance, modsDir, resolved, progress);
            }
        }
        ModInstaller local = new ModInstaller(new ModrinthClient(http), downloader);
        for (Path jar : request.localMods) local.installLocal(instance, modsDir, jar, progress);
        if (loader != LoaderType.NONE) {
            for (Path jar : request.loaderOnlyMods) local.installLocal(instance, modsDir, jar, progress);
        }

        instances.save(instance);
        progress.stage("Done");
        return instance;
    }

    /** Builds the launch command, installing the Java runtime first if it went missing. */
    public LaunchCommand prepareLaunch(String name, Account account, LaunchOptions options, ProgressListener progress)
            throws IOException {
        Instance instance = instances.load(name);
        ResolvedVersion version = new VersionResolver(home.versions()).resolve(instance.versionId, RuleContext.of(os));
        Path java;
        if (instance.javaPath != null) {
            java = Paths.get(instance.javaPath);
            if (!Files.isRegularFile(java)) throw new IOException("Configured Java not found: " + java);
        } else {
            java = new JavaRuntimeInstaller(home, http, downloader, os).ensure(version.javaComponent(), progress);
        }
        if (os.family == OsInfo.Family.LINUX && usesLwjgl2(version) && !onPath("xrandr")) {
            // LWJGL 2 (Minecraft 1.12.2 and older) reads display modes through the xrandr tool and crashes without it.
            progress.warn("Minecraft " + version.rootId + " needs the 'xrandr' tool on Linux. Install it first "
                    + "(Debian/Ubuntu: x11-xserver-utils, Fedora: xrandr, Arch: xorg-xrandr).");
        }
        GameInstaller game = new GameInstaller(home, downloader, os);
        LaunchCommandBuilder builder = new LaunchCommandBuilder(home, os, BuildInfo.VERSION);
        return builder.build(version, java, instances.gameDir(instance), account, instance.memoryMb,
                game.logConfigPath(version), options);
    }

    static boolean usesLwjgl2(ResolvedVersion version) {
        for (var library : version.libraries) {
            if (library.coordinate.group.equals("org.lwjgl.lwjgl") && library.coordinate.artifact.equals("lwjgl")) return true;
        }
        return false;
    }

    static boolean onPath(String program) {
        String path = System.getenv("PATH");
        if (path == null) return false;
        for (String dir : path.split(java.io.File.pathSeparator)) {
            if (!dir.isEmpty() && Files.isExecutable(Paths.get(dir, program))) return true;
        }
        return false;
    }
}

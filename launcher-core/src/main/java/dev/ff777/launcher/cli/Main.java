package dev.ff777.launcher.cli;

import dev.ff777.launcher.BuildInfo;
import dev.ff777.launcher.FF777Launcher;
import dev.ff777.launcher.LauncherHome;
import dev.ff777.launcher.instance.Instance;
import dev.ff777.launcher.launch.Account;
import dev.ff777.launcher.launch.GameProcess;
import dev.ff777.launcher.launch.LaunchCommand;
import dev.ff777.launcher.launch.LaunchOptions;
import dev.ff777.launcher.util.OsInfo;
import dev.ff777.launcher.util.ProgressListener;
import dev.ff777.launcher.version.VersionManifest;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Command-line front end (milestone M2). The GUI (M3) uses the same {@link FF777Launcher} operations.
 *
 * <pre>
 * ff777 versions [--snapshots] [--all]
 * ff777 install &lt;instance&gt; --version &lt;id&gt; [--loader auto|none|fabric|legacy-fabric] [--loader-version v]
 *               [--mods sodium,iris,...|none] [--mod-file path]... [--memory MiB]
 * ff777 list
 * ff777 launch &lt;instance&gt; --offline &lt;name&gt; [--server host[:port]] [--memory MiB] [--width w --height h] [--dry-run]
 * </pre>
 */
public final class Main {
    private static final PrintStream OUT = System.out;

    private Main() {
    }

    public static void main(String[] argv) {
        if (System.getProperty("java.net.useSystemProxies") == null) System.setProperty("java.net.useSystemProxies", "true");
        int code;
        try {
            code = run(argv);
        } catch (IllegalArgumentException e) {
            System.err.println("Error: " + e.getMessage());
            code = 2;
        } catch (IOException e) {
            System.err.println("Error: " + e.getMessage());
            code = 1;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            code = 130;
        }
        System.exit(code);
    }

    static int run(String[] argv) throws IOException, InterruptedException {
        CliArgs args = CliArgs.parse(Arrays.asList(argv));
        String command = args.positional(0);
        if (command == null || args.flag("help") || command.equals("help")) {
            usage();
            return command == null ? 2 : 0;
        }
        OsInfo os = OsInfo.current();
        LauncherHome home = args.option("home") != null ? new LauncherHome(Paths.get(args.option("home"))) : LauncherHome.detect(os);
        FF777Launcher launcher = new FF777Launcher(home, os);

        switch (command) {
            case "versions":
                return versions(launcher, args);
            case "install":
                return install(launcher, args);
            case "list":
                return list(launcher);
            case "launch":
                return launch(launcher, args);
            default:
                throw new IllegalArgumentException("Unknown command: " + command + " (try: ff777 help)");
        }
    }

    private static int versions(FF777Launcher launcher, CliArgs args) throws IOException {
        VersionManifest manifest = launcher.manifest();
        boolean all = args.flag("all");
        boolean snapshots = args.flag("snapshots");
        OUT.println("Latest release: " + manifest.latestRelease + ", latest snapshot: " + manifest.latestSnapshot);
        int shown = 0;
        for (VersionManifest.Entry e : manifest.versions) {
            boolean show = all || "release".equals(e.type()) || (snapshots && "snapshot".equals(e.type()));
            if (!show) continue;
            OUT.printf("  %-24s %-10s %s%n", e.id(), e.type(), e.releaseTime() == null ? "" : e.releaseTime().substring(0, 10));
            shown++;
        }
        OUT.println(shown + " versions");
        return 0;
    }

    private static int install(FF777Launcher launcher, CliArgs args) throws IOException {
        FF777Launcher.InstallRequest request = new FF777Launcher.InstallRequest();
        request.name = require(args.positional(1), "instance name");
        request.gameVersion = args.option("version");
        if (args.option("loader") != null) request.loader = args.option("loader");
        request.loaderVersion = args.option("loader-version");
        String mods = args.option("mods");
        if (mods != null) {
            request.mods = new ArrayList<>();
            if (!mods.equals("none")) {
                for (String m : mods.split(",")) {
                    if (!m.isBlank()) request.mods.add(m.trim());
                }
            }
        }
        for (String file : args.options("mod-file")) request.localMods.add(Paths.get(file));
        request.memoryMb = intOption(args, "memory");

        long start = System.nanoTime();
        Instance instance = launcher.install(request, new ConsoleProgress());
        OUT.printf("Installed '%s': Minecraft %s, loader %s%s, %d mods, in %.1fs%n", instance.name, instance.gameVersion,
                instance.loader, instance.loaderVersion != null ? " " + instance.loaderVersion : "", instance.mods.size(),
                (System.nanoTime() - start) / 1e9);
        OUT.println("Game folder: " + launcher.instances.gameDir(instance));
        return 0;
    }

    private static int list(FF777Launcher launcher) throws IOException {
        List<String> names = launcher.instances.names();
        if (names.isEmpty()) OUT.println("No instances. Create one with: ff777 install <name> --version <id>");
        for (String name : names) {
            Instance i = launcher.instances.load(name);
            OUT.printf("  %-20s Minecraft %-10s %s%s, %d mods%n", name, i.gameVersion, i.loader,
                    i.loaderVersion != null ? " " + i.loaderVersion : "", i.mods.size());
        }
        return 0;
    }

    private static int launch(FF777Launcher launcher, CliArgs args) throws IOException, InterruptedException {
        String name = require(args.positional(1), "instance name");
        String offline = args.option("offline");
        if (offline == null) {
            throw new IllegalArgumentException("Microsoft sign-in arrives in a later milestone; for now use --offline <name> (development builds only)");
        }
        if (!BuildInfo.devMode()) {
            throw new IllegalArgumentException("Offline accounts are only available in development builds (set FF777_DEV=1)");
        }
        Account account = Account.offline(offline);
        LaunchOptions options = new LaunchOptions();
        options.server = args.option("server");
        options.memoryMb = intOption(args, "memory");
        options.width = intOption(args, "width");
        options.height = intOption(args, "height");

        LaunchCommand command = launcher.prepareLaunch(name, account, options, new ConsoleProgress());
        if (args.flag("dry-run")) {
            OUT.println("Working directory: " + command.workingDir());
            for (String part : command.redacted()) OUT.println("  " + part);
            return 0;
        }
        OUT.println("Starting " + name + " as " + account.name() + " (offline)");
        GameProcess process = GameProcess.start(command, OUT::println);
        Runtime.getRuntime().addShutdownHook(new Thread(process::stop));
        int exit = process.waitFor();
        OUT.println("Game exited with code " + exit);
        return exit == 0 ? 0 : 1;
    }

    private static Integer intOption(CliArgs args, String key) {
        String v = args.option(key);
        if (v == null) return null;
        try {
            int n = Integer.parseInt(v);
            if (n <= 0) throw new NumberFormatException();
            return n;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("--" + key + " needs a positive number: " + v);
        }
    }

    private static String require(String value, String what) {
        if (value == null) throw new IllegalArgumentException("Missing " + what);
        return value;
    }

    private static void usage() {
        OUT.println("FF777 Launcher " + BuildInfo.VERSION + " (command line)");
        OUT.println();
        OUT.println("  ff777 versions [--snapshots] [--all]");
        OUT.println("  ff777 install <instance> --version <id> [--loader auto|none|fabric|legacy-fabric] [--loader-version <v>]");
        OUT.println("                [--mods sodium,lithium,iris,...|none] [--mod-file <jar>]... [--memory <MiB>]");
        OUT.println("  ff777 list");
        OUT.println("  ff777 launch <instance> --offline <name> [--server host[:port]] [--memory <MiB>] [--width <w> --height <h>] [--dry-run]");
        OUT.println();
        OUT.println("  --home <dir>   use another data folder (default: per-user app data, or FF777_HOME)");
        OUT.println("  Fabric instances get Sodium, Lithium, Iris and Fabric API unless --mods says otherwise.");
    }

    /** Prints stages, warnings and coarse progress (every 10% or every 3 seconds). */
    static final class ConsoleProgress implements ProgressListener {
        private long lastPrint;
        private long lastPercent = -1;

        @Override
        public synchronized void stage(String name) {
            OUT.println("==> " + name);
            lastPercent = -1;
            lastPrint = 0;
        }

        @Override
        public synchronized void progress(long done, long total) {
            if (total <= 0) return;
            long percent = done * 100 / total;
            long now = System.nanoTime();
            if (percent / 10 != lastPercent / 10 || now - lastPrint > 3_000_000_000L || done == total) {
                if (percent == lastPercent && done != total) return;
                OUT.printf("    %d/%d (%d%%)%n", done, total, percent);
                lastPercent = percent;
                lastPrint = now;
            }
        }

        @Override
        public synchronized void warn(String message) {
            OUT.println("    WARNING: " + message);
        }

        @Override
        public synchronized void info(String message) {
            OUT.println("    " + message);
        }
    }
}

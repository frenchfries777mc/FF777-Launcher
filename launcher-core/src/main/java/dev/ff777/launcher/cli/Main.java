package dev.ff777.launcher.cli;

import dev.ff777.launcher.BuildInfo;
import dev.ff777.launcher.FF777Launcher;
import dev.ff777.launcher.LauncherHome;
import dev.ff777.launcher.auth.AccountManager;
import dev.ff777.launcher.auth.AuthException;
import dev.ff777.launcher.auth.DeviceCode;
import dev.ff777.launcher.crash.CrashAnalyzer;
import dev.ff777.launcher.crash.CrashReport;
import dev.ff777.launcher.instance.Instance;
import dev.ff777.launcher.mods.ContentManager;
import dev.ff777.launcher.mods.ContentType;
import dev.ff777.launcher.mods.ModrinthClient;
import dev.ff777.launcher.mods.ShaderGrade;
import dev.ff777.launcher.perf.PerformancePreset;
import dev.ff777.launcher.perf.PresetApplier;
import dev.ff777.launcher.perf.SystemInfo;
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
import java.util.UUID;

/**
 * Command-line front end. The GUI uses the same {@link FF777Launcher} and {@link AccountManager} operations.
 *
 * <pre>
 * ff777 versions [--snapshots] [--all]
 * ff777 install &lt;instance&gt; --version &lt;id&gt; [--loader auto|none|fabric|legacy-fabric] [--loader-version v]
 *               [--mods sodium,iris,...|none] [--mod-file path]... [--memory MiB]
 * ff777 list
 * ff777 login
 * ff777 accounts [--select &lt;name&gt;]
 * ff777 logout &lt;name&gt;
 * ff777 launch &lt;instance&gt; [--account &lt;name&gt; | --offline &lt;name&gt;] [--server host[:port]] [--memory MiB]
 *              [--width w --height h] [--dry-run]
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
            case "login":
                return login(accounts(home, os));
            case "accounts":
                return listAccounts(accounts(home, os), args);
            case "logout":
                return logout(accounts(home, os), args);
            case "search":
                return search(launcher, args);
            case "add":
                return add(launcher, args);
            case "content":
                return content(launcher, args);
            case "preset":
                return preset(launcher, args);
            case "crash":
                return crash(launcher, args);
            case "sysinfo":
                return sysinfo(launcher);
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

    private static AccountManager accounts(LauncherHome home, OsInfo os) throws IOException {
        return AccountManager.official(home, os);
    }

    private static int login(AccountManager accounts) throws IOException {
        DeviceCode code = accounts.beginLogin();
        OUT.println("To sign in, open " + code.verificationUri() + " in a browser (phone or computer)");
        OUT.println("and enter the code:  " + code.userCode());
        OUT.println("Waiting... (Ctrl+C to cancel)");
        try {
            AccountManager.SavedAccount account = accounts.finishLogin(code, () -> false, step -> OUT.println("  " + switch (step) {
                case XBOX -> "Signing in to Xbox Live";
                case MINECRAFT -> "Signing in to Minecraft";
                case PROFILE -> "Reading the Minecraft profile";
            }));
            OUT.println("Signed in as " + account.name() + (accounts.securelyStored(account)
                    ? "" : " (no keyring found: the sign-in is saved in a file only you can read)"));
            return 0;
        } catch (AuthException e) {
            OUT.println(explain(e));
            return 1;
        }
    }

    private static int listAccounts(AccountManager accounts, CliArgs args) throws IOException {
        String select = args.option("select");
        if (select != null) {
            AccountManager.SavedAccount a = accounts.find(select)
                    .orElseThrow(() -> new IllegalArgumentException("No account named " + select));
            accounts.select(a.id());
        }
        UUID selected = accounts.selected().map(AccountManager.SavedAccount::id).orElse(null);
        if (accounts.accounts().isEmpty()) OUT.println("No accounts. Sign in with: ff777 login");
        for (AccountManager.SavedAccount a : accounts.accounts()) {
            OUT.printf("%s %-16s %s  (%s)%n", a.id().equals(selected) ? "*" : " ", a.name(), a.id(), a.store());
        }
        return 0;
    }

    private static int logout(AccountManager accounts, CliArgs args) throws IOException {
        String name = require(args.positional(1), "account name");
        AccountManager.SavedAccount a = accounts.find(name).orElseThrow(() -> new IllegalArgumentException("No account named " + name));
        accounts.remove(a.id());
        OUT.println("Signed out " + a.name() + " and deleted its saved sign-in");
        return 0;
    }

    /** One line a player can act on, for each {@link AuthException.Reason}. */
    static String explain(AuthException e) {
        return switch (e.reason) {
            case CANCELLED -> "Sign-in cancelled.";
            case CODE_EXPIRED -> "The code expired before it was entered. Run ff777 login again.";
            case DECLINED -> "The permission request was declined on the Microsoft page.";
            case SIGN_IN_AGAIN -> "The saved sign-in no longer works. Sign in again with: ff777 login";
            case APP_NOT_APPROVED -> "Minecraft services do not accept FF777 Launcher yet: Microsoft has not approved its app ID. "
                    + "Try again after the approval.";
            case NO_XBOX_ACCOUNT -> "This Microsoft account has no Xbox profile. Sign in once at xbox.com to create one.";
            case XBOX_UNAVAILABLE -> "Xbox Live is not available in this account's country or region.";
            case ADULT_VERIFICATION -> "Korean accounts must complete age verification on xbox.com before playing.";
            case CHILD_ACCOUNT -> "This is a child account: an adult must add it to a Microsoft family group.";
            case NOT_OWNED -> "This account does not own Minecraft: Java Edition, or has not chosen a profile name at minecraft.net yet.";
            case RATE_LIMITED -> "Too many sign-in attempts. Wait a few minutes and try again.";
            case SERVICE_ERROR -> "Sign-in failed: " + e.getMessage();
        };
    }

    private static int launch(FF777Launcher launcher, CliArgs args) throws IOException, InterruptedException {
        String name = require(args.positional(1), "instance name");
        String offline = args.option("offline");
        Account account;
        if (offline != null) {
            if (!BuildInfo.devMode()) {
                throw new IllegalArgumentException("Offline accounts are only available in development builds (set FF777_DEV=1)");
            }
            account = Account.offline(offline);
        } else {
            AccountManager accounts = accounts(launcher.home, launcher.os);
            String wanted = args.option("account");
            AccountManager.SavedAccount saved = (wanted != null ? accounts.find(wanted) : accounts.selected())
                    .orElseThrow(() -> new IllegalArgumentException(wanted != null
                            ? "No account named " + wanted : "Not signed in. Run: ff777 login"));
            try {
                account = accounts.launchAccount(accounts.session(saved.id(), step -> { }));
            } catch (AuthException e) {
                OUT.println(explain(e));
                return 1;
            }
        }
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
        OUT.println("Starting " + name + " as " + account.name() + (account.offline() ? " (offline)" : ""));
        GameProcess process = GameProcess.start(command, OUT::println);
        Runtime.getRuntime().addShutdownHook(new Thread(process::stop));
        int exit = process.waitFor();
        OUT.println("Game exited with code " + exit);
        return exit == 0 ? 0 : 1;
    }

    private static ContentType typeOption(CliArgs args) {
        String t = args.option("type");
        if (t == null) return ContentType.MOD;
        ContentType type = ContentType.byModrinthType(t.replace("-", "").replace("_", "").toLowerCase(java.util.Locale.ROOT));
        if (type == null) throw new IllegalArgumentException("--type must be mod, shader or resourcepack: " + t);
        return type;
    }

    private static int search(FF777Launcher launcher, CliArgs args) throws IOException {
        ContentType type = typeOption(args);
        String gameVersion = args.option("version");
        String loader = null;
        if (args.option("instance") != null) {
            Instance instance = launcher.instances.load(args.option("instance"));
            gameVersion = instance.gameVersion;
            loader = ContentManager.searchLoader(instance, type);
        } else if (type == ContentType.MOD) {
            loader = "fabric";
        } else if (type == ContentType.SHADER) {
            loader = "iris";
        }
        String text = String.join(" ", args.positionals().subList(Math.min(1, args.positionals().size()), args.positionals().size()));
        ModrinthClient.SearchPage page = launcher.content().modrinth().search(new ModrinthClient.SearchQuery(text, type,
                gameVersion, loader, ModrinthClient.Sort.RELEVANCE, 0, 15));
        for (ModrinthClient.SearchHit hit : page.hits()) {
            String extra = "";
            ShaderGrade.Range grade = hit.shaderGrade();
            if (type == ContentType.SHADER && grade.known()) extra = "  [" + grade.lightest().tag + "-" + grade.heaviest().tag + "]";
            if (type == ContentType.RESOURCE_PACK && hit.resolution() != null) extra = "  [" + hit.resolution() + "]";
            OUT.printf("  %-28s %10d downloads  %s%s%n", hit.slug(), hit.downloads(), hit.title(), extra);
        }
        OUT.println(page.total() + " results");
        return 0;
    }

    private static int add(FF777Launcher launcher, CliArgs args) throws IOException {
        Instance instance = launcher.instances.load(require(args.positional(1), "instance name"));
        String project = require(args.positional(2), "Modrinth project (slug or id)");
        ContentType type = typeOption(args);
        List<ModrinthClient.ModVersion> written = launcher.content().install(instance, type, project, null, new ConsoleProgress());
        for (ModrinthClient.ModVersion v : written) OUT.println("  added " + v.fileName() + " (" + v.versionNumber() + ")");
        return 0;
    }

    private static int content(FF777Launcher launcher, CliArgs args) throws IOException {
        Instance instance = launcher.instances.load(require(args.positional(1), "instance name"));
        ContentType type = typeOption(args);
        ContentManager manager = launcher.content();
        ContentManager.UpdateCheck check = args.flag("updates") ? manager.checkUpdates(instance, type) : null;
        for (ContentManager.Entry e : manager.list(instance, type)) {
            String state = e.active() ? "on " : "off";
            String update = "";
            if (check != null && check.updates().containsKey(e.fileName())) {
                update = "  -> " + check.updates().get(e.fileName()).latest().versionNumber();
            }
            OUT.printf("  [%s] %-34s %-18s %s%s%n", state, e.title(), e.version() == null ? "" : e.version(), e.fileName(), update);
        }
        if (check != null) OUT.println(check.updates().size() + " updates, " + check.known().size() + " files known to Modrinth");
        return 0;
    }

    private static int preset(FF777Launcher launcher, CliArgs args) throws IOException {
        Instance instance = launcher.instances.load(require(args.positional(1), "instance name"));
        PerformancePreset preset = PerformancePreset.byId(require(args.positional(2), "preset (low, balanced, high)"));
        if (preset == null) throw new IllegalArgumentException("Preset must be low, balanced or high");
        PresetApplier.GameInfo game = PresetApplier.GameInfo.read(instance.gameVersion, launcher.clientJar(instance));
        PresetApplier.Result r = PresetApplier.apply(launcher.instances.gameDir(instance), game, preset);
        instance.preset = preset.id();
        launcher.instances.save(instance);
        OUT.println("Applied " + preset.id() + ": " + String.join(", ", r.optionKeys())
                + (r.sodiumChanged() ? "; Sodium settings" : "") + (r.shadersTurnedOff() ? "; shaders turned off" : ""));
        return 0;
    }

    private static int crash(FF777Launcher launcher, CliArgs args) throws IOException {
        Instance instance = launcher.instances.load(require(args.positional(1), "instance name"));
        CrashReport report = CrashAnalyzer.analyze(launcher.instances.gameDir(instance), 0, List.of(), 1, instance.memoryMb);
        if (report.crashReport() != null) OUT.println("Crash report: " + report.crashReport());
        for (CrashReport.Finding f : report.findings()) {
            OUT.println("  " + f.kind() + (f.mods().isEmpty() ? "" : " " + f.mods().stream()
                    .map(m -> m.name() + (m.fileName() != null ? " (" + m.fileName() + ")" : "")).toList()));
            if (f.evidence() != null) OUT.println("    " + f.evidence());
            for (CrashReport.Action a : f.actions()) OUT.println("    fix: " + a.type() + (a.target() != null ? " " + a.target() : ""));
        }
        return 0;
    }

    private static int sysinfo(FF777Launcher launcher) throws IOException {
        List<java.nio.file.Path> logs = new ArrayList<>();
        for (String name : launcher.instances.names()) {
            logs.add(launcher.instances.gameDir(launcher.instances.load(name)).resolve("logs").resolve("latest.log"));
        }
        SystemInfo info = SystemInfo.detect(launcher.os, logs);
        OUT.println("Memory: " + info.memoryMb() + " MiB, cores: " + info.cores());
        OUT.println("Graphics: " + (info.gpu() == null ? "unknown" : info.gpu()) + " (" + info.tier() + ")");
        OUT.println("Recommended preset: " + info.recommendedPreset().id()
                + ", shaders up to: " + (info.maxShaderGrade() == null ? "none" : info.maxShaderGrade().tag));
        return 0;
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
        OUT.println("  ff777 login                      sign in with a Microsoft account that owns Minecraft");
        OUT.println("  ff777 accounts [--select <name>]");
        OUT.println("  ff777 logout <name>");
        OUT.println("  ff777 launch <instance> [--account <name>] [--server host[:port]] [--memory <MiB>] [--width <w> --height <h>] [--dry-run]");
        if (BuildInfo.devMode()) OUT.println("               [--offline <name>]   development builds only");
        OUT.println("  ff777 search <words> [--type mod|shader|resourcepack] [--instance <name> | --version <id>]");
        OUT.println("  ff777 add <instance> <modrinth-project> [--type mod|shader|resourcepack]");
        OUT.println("  ff777 content <instance> [--type mod|shader|resourcepack] [--updates]");
        OUT.println("  ff777 preset <instance> low|balanced|high");
        OUT.println("  ff777 crash <instance>          explain the newest crash");
        OUT.println("  ff777 sysinfo                    memory, graphics card and the suggested preset");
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

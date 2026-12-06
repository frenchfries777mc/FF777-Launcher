package dev.ff777.launcher.app;

import dev.ff777.launcher.BuildInfo;
import dev.ff777.launcher.FF777Launcher;
import dev.ff777.launcher.instance.Instance;
import dev.ff777.launcher.launch.Account;
import dev.ff777.launcher.launch.GameProcess;
import dev.ff777.launcher.launch.LaunchCommand;
import dev.ff777.launcher.launch.LaunchOptions;
import dev.ff777.launcher.util.ProgressListener;
import dev.ff777.launcher.version.VersionManifest;

import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * State of the launcher window and the long-running work behind it. All listener callbacks and all public
 * methods run on the Swing event thread; installs and launches run on one background thread.
 */
public final class AppController {
    public interface Listener {
        default void instancesChanged() {
        }

        default void busyChanged() {
        }

        default void gameStateChanged() {
        }

        default void progress(String stage, long done, long total) {
        }

        default void gameOutput(List<String> lines) {
        }

        default void notice(String message, boolean warning) {
        }

        default void failed(String title, Throwable error) {
        }

        default void gameExited(int code, boolean stoppedByUser) {
        }
    }

    public final FF777Launcher launcher;
    public final AppSettings settings;
    private final Path settingsFile;
    private final List<Listener> listeners = new ArrayList<>();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ff777-launcher-worker");
        t.setDaemon(true);
        return t;
    });
    private final ConcurrentLinkedQueue<String> output = new ConcurrentLinkedQueue<>();

    private List<Instance> instances = new ArrayList<>();
    private String busyLabel;
    private GameProcess game;
    private String runningInstance;
    private boolean stopRequested;
    private VersionManifest manifest;

    public AppController(FF777Launcher launcher, AppSettings settings, Path settingsFile) {
        this.launcher = launcher;
        this.settings = settings;
        this.settingsFile = settingsFile;
        // Game output arrives on a reader thread; hand it to the UI in batches to keep the window responsive.
        Timer drain = new Timer(120, e -> {
            if (output.isEmpty()) return;
            List<String> batch = new ArrayList<>();
            String line;
            while ((line = output.poll()) != null && batch.size() < 2000) batch.add(line);
            for (Listener l : listeners) l.gameOutput(batch);
        });
        drain.start();
        reloadInstances();
    }

    public void addListener(Listener listener) {
        listeners.add(listener);
    }

    // ---- instances ------------------------------------------------------------------------------------------

    public List<Instance> instances() {
        return instances;
    }

    public Instance selected() {
        for (Instance i : instances) {
            if (i.name.equals(settings.selectedInstance)) return i;
        }
        return instances.isEmpty() ? null : instances.get(0);
    }

    public void select(String name) {
        settings.selectedInstance = name;
        saveSettings();
        for (Listener l : listeners) l.instancesChanged();
    }

    public void reloadInstances() {
        List<Instance> loaded = new ArrayList<>();
        try {
            for (String name : launcher.instances.names()) {
                try {
                    loaded.add(launcher.instances.load(name));
                } catch (IOException e) {
                    // A broken instance file is skipped; the others still show.
                }
            }
        } catch (IOException e) {
            fail(I18n.t("error.instances"), e);
        }
        instances = loaded;
        for (Listener l : listeners) l.instancesChanged();
    }

    public void saveSettings() {
        try {
            settings.save(settingsFile);
        } catch (IOException e) {
            fail(I18n.t("error.settings"), e);
        }
    }

    // ---- busy state -----------------------------------------------------------------------------------------

    public boolean busy() {
        return busyLabel != null;
    }

    public String busyLabel() {
        return busyLabel;
    }

    private void setBusy(String label) {
        busyLabel = label;
        for (Listener l : listeners) l.busyChanged();
    }

    // ---- version list ---------------------------------------------------------------------------------------

    /** Loads Mojang's version list in the background (cached after the first call). */
    public void loadManifest(Consumer<VersionManifest> onLoaded) {
        if (manifest != null) {
            onLoaded.accept(manifest);
            return;
        }
        worker.submit(() -> {
            try {
                VersionManifest m = launcher.manifest();
                SwingUtilities.invokeLater(() -> {
                    manifest = m;
                    onLoaded.accept(m);
                });
            } catch (IOException e) {
                SwingUtilities.invokeLater(() -> fail(I18n.t("error.versions"), e));
            }
        });
    }

    // ---- install --------------------------------------------------------------------------------------------

    /**
     * Creates or repairs an instance in the background.
     *
     * @param optimizationMods install Sodium, Lithium, Iris (Fabric only)
     */
    public void install(String name, String gameVersion, String loader, boolean optimizationMods, Integer memoryMb,
                        Consumer<Instance> onDone) {
        if (busy()) return;
        setBusy(I18n.t("status.installing", name));
        worker.submit(() -> {
            try {
                FF777Launcher.InstallRequest request = new FF777Launcher.InstallRequest();
                request.name = name;
                request.gameVersion = gameVersion;
                request.loader = loader;
                request.memoryMb = memoryMb;
                if (!optimizationMods) request.mods = List.of("fabric-api");
                Path bundled = BundledMods.extract(gameVersion, launcher.home.cache().resolve("bundled-mods"));
                if (bundled != null) request.fabricOnlyMods.add(bundled);
                Instance instance = launcher.install(request, uiProgress());
                SwingUtilities.invokeLater(() -> {
                    setBusy(null);
                    settings.selectedInstance = instance.name;
                    saveSettings();
                    reloadInstances();
                    for (Listener l : listeners) l.notice(I18n.t("notice.installed", instance.name), false);
                    if (onDone != null) onDone.accept(instance);
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> {
                    setBusy(null);
                    reloadInstances();
                    fail(I18n.t("error.install", name), e);
                });
            }
        });
    }

    /** Installs the instance again with its stored settings (repairs missing or broken files). */
    public void repair(Instance instance) {
        boolean optimization = instance.hasModFile("sodium") || instance.mods.isEmpty();
        install(instance.name, instance.gameVersion, instance.loader, optimization, null, null);
    }

    public void delete(Instance instance) {
        if (busy() || instance.name.equals(runningInstance)) return;
        try {
            launcher.instances.delete(instance.name);
        } catch (IOException e) {
            fail(I18n.t("error.delete", instance.name), e);
        }
        if (instance.name.equals(settings.selectedInstance)) {
            settings.selectedInstance = null;
            saveSettings();
        }
        reloadInstances();
    }

    // ---- play -----------------------------------------------------------------------------------------------

    public boolean gameRunning() {
        return game != null;
    }

    public String runningInstance() {
        return runningInstance;
    }

    /** True when this build may launch at all (until Microsoft sign-in lands, only development builds can). */
    public static boolean canPlay() {
        return BuildInfo.devMode();
    }

    public void play(Instance instance, String server) {
        if (busy() || game != null || instance == null) return;
        if (!canPlay()) {
            for (Listener l : listeners) l.notice(I18n.t("notice.signInSoon"), true);
            return;
        }
        Account account = Account.offline(settings.offlineName);
        setBusy(I18n.t("status.starting", instance.name));
        worker.submit(() -> {
            try {
                LaunchOptions options = new LaunchOptions();
                options.server = server;
                LaunchCommand command = launcher.prepareLaunch(instance.name, account, options, uiProgress());
                output.add("[FF777] " + I18n.t("log.starting", instance.name, account.name()));
                GameProcess process = GameProcess.start(command, output::add);
                SwingUtilities.invokeLater(() -> {
                    game = process;
                    runningInstance = instance.name;
                    stopRequested = false;
                    setBusy(null);
                    for (Listener l : listeners) l.gameStateChanged();
                });
                int code = process.waitFor();
                output.add("[FF777] " + I18n.t("log.exited", code));
                SwingUtilities.invokeLater(() -> {
                    boolean byUser = stopRequested;
                    game = null;
                    runningInstance = null;
                    for (Listener l : listeners) l.gameStateChanged();
                    for (Listener l : listeners) l.gameExited(code, byUser);
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> {
                    setBusy(null);
                    fail(I18n.t("error.launch", instance.name), e);
                });
            }
        });
    }

    public void stopGame() {
        if (game != null) {
            stopRequested = true;
            game.stop();
        }
    }

    // ---- helpers --------------------------------------------------------------------------------------------

    private void fail(String title, Throwable error) {
        for (Listener l : listeners) l.failed(title, error);
    }

    private ProgressListener uiProgress() {
        return new ProgressListener() {
            private volatile String stage = "";

            @Override
            public void stage(String name) {
                stage = name;
                SwingUtilities.invokeLater(() -> {
                    for (Listener l : listeners) l.progress(name, 0, 0);
                });
            }

            @Override
            public void progress(long done, long total) {
                String s = stage;
                SwingUtilities.invokeLater(() -> {
                    for (Listener l : listeners) l.progress(s, done, total);
                });
            }

            @Override
            public void warn(String message) {
                output.add("[FF777] WARNING: " + message);
                SwingUtilities.invokeLater(() -> {
                    for (Listener l : listeners) l.notice(message, true);
                });
            }

            @Override
            public void info(String message) {
                output.add("[FF777] " + message);
            }
        };
    }
}

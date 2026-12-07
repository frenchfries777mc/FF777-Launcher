package dev.ff777.launcher.app;

import dev.ff777.launcher.BuildInfo;
import dev.ff777.launcher.FF777Launcher;
import dev.ff777.launcher.auth.AccountManager;
import dev.ff777.launcher.auth.AuthException;
import dev.ff777.launcher.auth.DeviceCode;
import dev.ff777.launcher.auth.MinecraftLogin;
import dev.ff777.launcher.util.Hashing;
import dev.ff777.launcher.instance.Instance;
import dev.ff777.launcher.launch.Account;
import dev.ff777.launcher.launch.GameProcess;
import dev.ff777.launcher.launch.LaunchCommand;
import dev.ff777.launcher.launch.LaunchOptions;
import dev.ff777.launcher.util.ProgressListener;
import dev.ff777.launcher.version.VersionManifest;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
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

        /** Accounts were added, removed or selected, or a skin finished loading. */
        default void accountsChanged() {
        }

        /** Playing needs a Microsoft sign-in first; {@code reason} explains why when it is not the first time. */
        default void signInRequired(String reason) {
        }
    }

    /** Which account the next game starts with. */
    public enum AccountKind { MICROSOFT, OFFLINE, NONE }

    /** Events of one sign-in, delivered on the Swing thread. */
    public interface SignInListener {
        void code(DeviceCode code);

        void step(MinecraftLogin.Step step);

        void done(AccountManager.SavedAccount account);

        void failed(String message, AuthException.Reason reason);
    }

    public final FF777Launcher launcher;
    public final AppSettings settings;
    /** Null only if the sign-in configuration could not be read (a broken build). */
    public final AccountManager accounts;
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
    private final Map<String, BufferedImage> faces = new HashMap<>();
    private final Set<String> facesLoading = new HashSet<>();
    private final ExecutorService skins = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ff777-skins");
        t.setDaemon(true);
        return t;
    });

    public AppController(FF777Launcher launcher, AccountManager accounts, AppSettings settings, Path settingsFile) {
        this.launcher = launcher;
        this.accounts = accounts;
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

    // ---- accounts ---------------------------------------------------------------------------------------------

    /**
     * Development builds may play offline (chosen in the account menu, or when no Microsoft account exists);
     * release builds always need a Microsoft account.
     */
    public AccountKind accountKind() {
        boolean dev = BuildInfo.devMode();
        if (dev && settings.useOffline) return AccountKind.OFFLINE;
        if (accounts != null && accounts.selected().isPresent()) return AccountKind.MICROSOFT;
        return dev ? AccountKind.OFFLINE : AccountKind.NONE;
    }

    public AccountManager.SavedAccount microsoftAccount() {
        return accountKind() == AccountKind.MICROSOFT ? accounts.selected().orElse(null) : null;
    }

    public List<AccountManager.SavedAccount> microsoftAccounts() {
        return accounts == null ? List.of() : accounts.accounts();
    }

    /** True when pressing play starts the game right away instead of asking the player to sign in. */
    public boolean canPlay() {
        return accountKind() != AccountKind.NONE;
    }

    public void useAccount(UUID id) {
        try {
            accounts.select(id);
        } catch (IOException e) {
            fail(I18n.t("error.accounts"), e);
        }
        settings.useOffline = false;
        saveSettings();
        accountsChanged();
    }

    /** Development builds only. */
    public void useOffline() {
        if (!BuildInfo.devMode()) return;
        settings.useOffline = true;
        saveSettings();
        accountsChanged();
    }

    public void signOut(UUID id) {
        if (accounts == null) return;
        String name = accounts.find(id).map(AccountManager.SavedAccount::name).orElse("");
        try {
            accounts.remove(id);
        } catch (IOException e) {
            fail(I18n.t("error.accounts"), e);
        }
        for (Listener l : listeners) l.notice(I18n.t("notice.signedOut", name), false);
        accountsChanged();
    }

    /**
     * Starts a Microsoft sign-in on its own thread (waiting for the player can take minutes, and installs must
     * not wait for it). Returns a handle whose {@code set(true)} cancels the sign-in.
     */
    public AtomicBoolean signIn(SignInListener listener) {
        AtomicBoolean cancelled = new AtomicBoolean();
        Thread t = new Thread(() -> {
            try {
                DeviceCode code = accounts.beginLogin();
                SwingUtilities.invokeLater(() -> listener.code(code));
                AccountManager.SavedAccount account = accounts.finishLogin(code, cancelled::get,
                        step -> SwingUtilities.invokeLater(() -> listener.step(step)));
                boolean secure = accounts.securelyStored(account);
                SwingUtilities.invokeLater(() -> {
                    settings.useOffline = false;
                    saveSettings();
                    accountsChanged();
                    listener.done(account);
                    for (Listener l : listeners) {
                        l.notice(secure ? I18n.t("notice.signedIn", account.name()) : I18n.t("notice.insecureStore"), !secure);
                    }
                });
            } catch (AuthException e) {
                SwingUtilities.invokeLater(() -> listener.failed(AuthText.explain(e), e.reason));
            } catch (Exception e) {
                String message = I18n.t("auth.network", e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
                SwingUtilities.invokeLater(() -> listener.failed(message, AuthException.Reason.SERVICE_ERROR));
            }
        }, "ff777-sign-in");
        t.setDaemon(true);
        t.start();
        return cancelled;
    }

    /**
     * The face (8x8, with the hat layer) from the account's skin, or null while it loads or when there is none.
     * Skins come only from Mojang's texture server and are cached in the data folder.
     */
    public BufferedImage face(AccountManager.SavedAccount account) {
        String url = account == null ? null : account.skinUrl();
        if (url == null || !MinecraftLogin.isTextureUrl(url)) return null;
        if (faces.containsKey(url)) return faces.get(url);
        if (facesLoading.add(url)) {
            skins.submit(() -> {
                BufferedImage face = null;
                try {
                    String name = Hashing.sha1Hex(url.getBytes(StandardCharsets.UTF_8)) + ".png";
                    Path file = launcher.home.cache().resolve("skins").resolve(name);
                    if (!Files.isRegularFile(file)) launcher.http().download(url, file, null, -1);
                    face = SkinFace.from(ImageIO.read(file.toFile()));
                } catch (IOException | RuntimeException e) {
                    // No face: the avatar shows the first letter instead.
                }
                BufferedImage result = face;
                SwingUtilities.invokeLater(() -> {
                    faces.put(url, result);
                    accountsChanged();
                });
            });
        }
        return null;
    }

    private void accountsChanged() {
        for (Listener l : listeners) l.accountsChanged();
    }

    public void play(Instance instance, String server) {
        if (busy() || game != null || instance == null) return;
        AccountKind kind = accountKind();
        if (kind == AccountKind.NONE) {
            for (Listener l : listeners) l.signInRequired(null);
            return;
        }
        AccountManager.SavedAccount microsoft = kind == AccountKind.MICROSOFT ? accounts.selected().orElse(null) : null;
        setBusy(I18n.t("status.starting", instance.name));
        worker.submit(() -> {
            try {
                Account account;
                if (microsoft != null) {
                    SwingUtilities.invokeLater(() -> {
                        for (Listener l : listeners) l.progress(I18n.t("stage.account"), 0, 0);
                    });
                    account = accounts.launchAccount(accounts.session(microsoft.id(), step -> { }));
                } else {
                    account = Account.offline(settings.offlineName);
                }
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
            } catch (AuthException e) {
                SwingUtilities.invokeLater(() -> {
                    setBusy(null);
                    if (e.reason == AuthException.Reason.SIGN_IN_AGAIN) {
                        for (Listener l : listeners) l.signInRequired(AuthText.explain(e));
                    } else {
                        fail(I18n.t("error.signIn"), new IOException(AuthText.explain(e)));
                    }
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

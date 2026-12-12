package dev.ff777.launcher.app;

import dev.ff777.launcher.BuildInfo;
import dev.ff777.launcher.FF777Launcher;
import dev.ff777.launcher.auth.AccountManager;
import dev.ff777.launcher.auth.AuthException;
import dev.ff777.launcher.auth.DeviceCode;
import dev.ff777.launcher.auth.MinecraftLogin;
import dev.ff777.launcher.app.ui.RemoteImages;
import dev.ff777.launcher.crash.CrashAnalyzer;
import dev.ff777.launcher.crash.CrashReport;
import dev.ff777.launcher.mods.ContentManager;
import dev.ff777.launcher.mods.ContentType;
import dev.ff777.launcher.perf.PerformancePreset;
import dev.ff777.launcher.perf.PresetApplier;
import dev.ff777.launcher.perf.SystemInfo;
import dev.ff777.launcher.util.Hashing;
import dev.ff777.launcher.instance.Instance;
import dev.ff777.launcher.launch.Account;
import dev.ff777.launcher.launch.GameProcess;
import dev.ff777.launcher.launch.LaunchCommand;
import dev.ff777.launcher.launch.LaunchOptions;
import dev.ff777.launcher.util.ProgressListener;
import dev.ff777.launcher.version.VersionManifest;
import dev.ff777.launcher.instance.WorldBackups;
import dev.ff777.launcher.instance.InstanceCopier;
import dev.ff777.launcher.stats.PlayLog;
import dev.ff777.launcher.logs.LogRedactor;
import dev.ff777.launcher.logs.LogUpload;
import dev.ff777.launcher.mods.Mrpack;
import dev.ff777.launcher.mods.ModrinthClient;
import dev.ff777.launcher.update.UpdateKey;
import dev.ff777.launcher.update.Updater;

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
import java.time.ZoneId;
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

        /** Mods, shader packs, resource packs or settings of an instance changed on disk. */
        default void contentChanged(String instance) {
        }

        /** The game stopped with an error; {@code report} says what the crash helper found. */
        default void crashed(String instance, CrashReport report) {
        }

        /** Another page asked to show a kind of content (e.g. the crash helper asking for mod updates). */
        default void showContent(ContentType type, boolean installed, boolean checkUpdates) {
        }

        /** GitHub has a newer launcher than this one. */
        default void updateAvailable(Updater.Release release) {
        }
    }

    /** Work on files or the network that may fail. */
    public interface IoCall<T> {
        T call() throws Exception;
    }

    /** A change to an instance, run with a fresh copy of it loaded from disk. */
    public interface InstanceCall<T> {
        T call(Instance instance) throws Exception;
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
    private final ContentManager content;
    private final RemoteImages images;
    /** Searches and other read-only network work, so they never wait behind an install. */
    private final ExecutorService lookups = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "ff777-lookups");
        t.setDaemon(true);
        return t;
    });
    private SystemInfo systemInfo;
    private final List<Consumer<SystemInfo>> systemInfoWaiters = new ArrayList<>();
    /** The latest lines of the running game, for the crash helper. */
    private final java.util.ArrayDeque<String> gameLines = new java.util.ArrayDeque<>();
    private static final int GAME_LINES = 4000;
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
        this.content = launcher.content();
        this.images = new RemoteImages(launcher.http(), launcher.home.cache().resolve("modrinth-images"));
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

    /** Favourite servers were added, changed or removed. */
    public void serversChanged() {
        saveSettings();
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
                if (bundled != null) request.loaderOnlyMods.add(bundled);
                Instance instance = launcher.install(request, uiProgress());
                applyFirstPreset(instance);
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

    // ---- clone and settings copy -----------------------------------------------------------------------------

    /** True when a new instance could take this name (valid and not used). */
    public boolean nameFree(String name) {
        try {
            dev.ff777.launcher.instance.InstanceStore.checkName(name);
        } catch (IllegalArgumentException e) {
            return false;
        }
        return !launcher.instances.exists(name);
    }

    /** Copies an instance under a new name (mods, settings, packs; worlds only if asked) and selects the copy. */
    public void cloneInstance(Instance source, String newName, boolean includeWorlds) {
        if (busy() || source == null || source.name.equals(runningInstance)) return;
        setBusy(I18n.t("status.cloning", source.name));
        worker.submit(() -> {
            try {
                Instance copy = InstanceCopier.cloneInstance(launcher.instances, launcher.instances.load(source.name),
                        newName, includeWorlds);
                SwingUtilities.invokeLater(() -> {
                    setBusy(null);
                    settings.selectedInstance = copy.name;
                    saveSettings();
                    reloadInstances();
                    for (Listener l : listeners) l.notice(I18n.t("notice.cloned", source.name, copy.name), false);
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> {
                    setBusy(null);
                    reloadInstances();
                    fail(I18n.t("error.clone", source.name), e);
                });
            }
        });
    }

    /** Which settings an instance has that another one could take. */
    public List<InstanceCopier.Part> settingsIn(Instance from) {
        return InstanceCopier.available(launcher.instances, from);
    }

    /** Copies settings from one instance into another (the target keeps a backup of each file it replaces). */
    public void copySettings(Instance from, Instance to, Set<InstanceCopier.Part> parts, Consumer<InstanceCopier.Result> onDone) {
        change(to, null, target -> InstanceCopier.copySettings(launcher.instances, launcher.instances.load(from.name), target, parts),
                onDone, I18n.t("error.copySettings", to.name));
    }

    // ---- content, presets, computer -------------------------------------------------------------------------

    public ContentManager content() {
        return content;
    }

    public RemoteImages images() {
        return images;
    }

    /** True unless the game of this instance is running (its files are in use and its settings would be overwritten). */
    public boolean canChange(Instance instance) {
        return instance != null && !instance.name.equals(runningInstance);
    }

    /** Read-only work in the background (searches, update checks); the callbacks run on the Swing thread. */
    public <T> void lookup(IoCall<T> call, Consumer<T> onDone, Consumer<Exception> onError) {
        lookups.submit(() -> {
            try {
                T result = call.call();
                SwingUtilities.invokeLater(() -> onDone.accept(result));
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> onError.accept(e));
            }
        });
    }

    /**
     * Changes an instance's files on the install thread, so changes never overlap with an install or repair. With a
     * {@code busyLabel} the status bar shows progress and other installs wait; quick changes pass null.
     */
    public <T> void change(Instance instance, String busyLabel, InstanceCall<T> call, Consumer<T> onDone, String errorTitle) {
        if (instance == null || !canChange(instance)) return;
        if (busyLabel != null) {
            if (busy()) return;
            setBusy(busyLabel);
        }
        String name = instance.name;
        worker.submit(() -> {
            try {
                T result = call.call(launcher.instances.load(name));
                SwingUtilities.invokeLater(() -> {
                    if (busyLabel != null) setBusy(null);
                    reloadInstances();
                    for (Listener l : listeners) l.contentChanged(name);
                    if (onDone != null) onDone.accept(result);
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> {
                    if (busyLabel != null) setBusy(null);
                    reloadInstances();
                    for (Listener l : listeners) l.contentChanged(name);
                    fail(errorTitle, e);
                });
            }
        });
    }

    /** Adds a Modrinth project (and what it needs) to the instance. */
    public void installContent(Instance instance, ContentType type, String projectId, String title, Runnable onDone) {
        change(instance, I18n.t("status.adding", title), i -> content.install(i, type, projectId, title, uiProgress()),
                written -> {
                    for (Listener l : listeners) l.notice(I18n.t("notice.added", title, instance.name), false);
                    if (onDone != null) onDone.run();
                }, I18n.t("error.add", title));
    }

    /** Replaces files with their newer Modrinth versions, keeping each one on or off as it was. */
    public void updateContent(Instance instance, ContentType type, List<ContentManager.Update> updates, Runnable onDone) {
        if (updates.isEmpty()) return;
        change(instance, I18n.t("status.updating", updates.size()), i -> {
            content.update(i, type, updates, gameInfo(i), uiProgress());
            return null;
        }, x -> {
            for (Listener l : listeners) l.notice(I18n.t("notice.updated", updates.size(), instance.name), false);
            if (onDone != null) onDone.run();
        }, I18n.t("error.update"));
    }

    public PresetApplier.GameInfo gameInfo(Instance instance) {
        return PresetApplier.GameInfo.read(instance.gameVersion, launcher.clientJar(instance));
    }

    public void applyPreset(Instance instance, PerformancePreset preset, Consumer<PresetApplier.Result> onDone) {
        change(instance, null, i -> {
            PresetApplier.Result r = PresetApplier.apply(launcher.instances.gameDir(i), gameInfo(i), preset);
            i.preset = preset.id();
            launcher.instances.save(i);
            return r;
        }, r -> {
            for (Listener l : listeners) {
                l.notice(I18n.t(r.shadersTurnedOff() ? "notice.presetShadersOff" : "notice.preset",
                        I18n.t("preset." + preset.id()), instance.name), false);
            }
            if (onDone != null) onDone.accept(r);
        }, I18n.t("error.preset"));
    }

    public void setMemory(Instance instance, int memoryMb, Runnable onDone) {
        change(instance, null, i -> {
            i.memoryMb = memoryMb;
            launcher.instances.save(i);
            return null;
        }, x -> {
            if (onDone != null) onDone.run();
        }, I18n.t("error.settings"));
    }

    /** Shows a short confirmation in the status bar. */
    public void notice(String message) {
        for (Listener l : listeners) l.notice(message, false);
    }

    /** Asks the content page to show a kind of content (used by the crash helper and the home page). */
    public void requestContent(ContentType type, boolean installed, boolean checkUpdates) {
        for (Listener l : listeners) l.showContent(type, installed, checkUpdates);
    }

    /** The computer's memory and graphics card; detected once in the background (it may run a system tool). */
    public void systemInfo(Consumer<SystemInfo> callback) {
        if (systemInfo != null) {
            callback.accept(systemInfo);
            return;
        }
        systemInfoWaiters.add(callback);
        if (systemInfoWaiters.size() > 1) return;
        lookups.submit(() -> {
            SystemInfo info = detectSystem();
            SwingUtilities.invokeLater(() -> {
                systemInfo = info;
                List<Consumer<SystemInfo>> waiters = new ArrayList<>(systemInfoWaiters);
                systemInfoWaiters.clear();
                waiters.forEach(w -> w.accept(info));
            });
        });
    }

    private SystemInfo detectSystem() {
        List<Path> logs = new ArrayList<>();
        try {
            for (String name : launcher.instances.names()) {
                Path log = launcher.instances.gameDir(launcher.instances.load(name)).resolve("logs").resolve("latest.log");
                if (Files.isRegularFile(log)) logs.add(log);
            }
        } catch (IOException e) {
            // Detect without logs.
        }
        // The most recently played game names the graphics card the player uses now.
        logs.sort((a, b) -> Long.compare(modified(b), modified(a)));
        return SystemInfo.detect(launcher.os, logs);
    }

    private static long modified(Path p) {
        try {
            return Files.getLastModifiedTime(p).toMillis();
        } catch (IOException e) {
            return 0;
        }
    }

    /** A new game folder starts with the preset that suits this computer (runs on the install thread). */
    private void applyFirstPreset(Instance instance) {
        Path gameDir = launcher.instances.gameDir(instance);
        if (Files.exists(gameDir.resolve("options.txt"))) return;
        try {
            SystemInfo info = systemInfo != null ? systemInfo : detectSystem();
            PerformancePreset preset = info.recommendedPreset();
            PresetApplier.apply(gameDir, gameInfo(instance), preset);
            instance.preset = preset.id();
            launcher.instances.save(instance);
            output.add("[FF777] " + I18n.t("log.preset", I18n.t("preset." + preset.id())));
        } catch (IOException | RuntimeException e) {
            // The game creates its own settings; the preset can still be chosen later.
        }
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
                    face = SkinFace.from(ImageIO.read(skinFile(url).toFile()));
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

    /** Downloads (or reads from the cache) the account's whole skin, for the skin dialog. */
    public void skin(AccountManager.SavedAccount account, Consumer<BufferedImage> onRead) {
        String url = account == null ? null : account.skinUrl();
        if (url == null || !MinecraftLogin.isTextureUrl(url)) {
            onRead.accept(null);
            return;
        }
        lookup(() -> ImageIO.read(skinFile(url).toFile()), onRead, e -> onRead.accept(null));
    }

    private Path skinFile(String url) throws IOException {
        String name = Hashing.sha1Hex(url.getBytes(StandardCharsets.UTF_8)) + ".png";
        Path file = launcher.home.cache().resolve("skins").resolve(name);
        if (!Files.isRegularFile(file)) launcher.http().download(url, file, null, -1);
        return file;
    }

    /** Uploads a new skin for a Microsoft account; {@code onDone} gets null on failure (already reported). */
    public void changeSkin(AccountManager.SavedAccount account, byte[] png, dev.ff777.launcher.auth.SkinClient.Variant variant,
                           Consumer<AccountManager.SavedAccount> onDone) {
        skinCall(() -> accounts.changeSkin(account.id(), png, variant, step -> { }), onDone);
    }

    /** Goes back to the default skin. */
    public void resetSkin(AccountManager.SavedAccount account, Consumer<AccountManager.SavedAccount> onDone) {
        skinCall(() -> accounts.resetSkin(account.id(), step -> { }), onDone);
    }

    private void skinCall(IoCall<AccountManager.SavedAccount> call, Consumer<AccountManager.SavedAccount> onDone) {
        lookup(call, saved -> {
            accountsChanged();
            onDone.accept(saved);
        }, e -> {
            String message = e instanceof AuthException auth ? AuthText.explain(auth) : e.getMessage();
            fail(I18n.t("error.skin"), new IOException(message, e));
            onDone.accept(null);
        });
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
                synchronized (gameLines) {
                    gameLines.clear();
                }
                long startedAt = System.currentTimeMillis();
                GameProcess process = GameProcess.start(command, line -> {
                    output.add(line);
                    synchronized (gameLines) {
                        if (gameLines.size() >= GAME_LINES) gameLines.removeFirst();
                        gameLines.addLast(line);
                    }
                });
                SwingUtilities.invokeLater(() -> {
                    game = process;
                    runningInstance = instance.name;
                    stopRequested = false;
                    setBusy(null);
                    for (Listener l : listeners) l.gameStateChanged();
                });
                // Wait on a thread of its own: installs and changes to other instances go on while the game runs.
                Thread waiter = new Thread(() -> awaitGame(process, instance, startedAt), "ff777-game-wait");
                waiter.setDaemon(true);
                waiter.start();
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

    /** Runs on the game's own waiting thread: reports the exit and, after an error, what the crash helper found. */
    private void awaitGame(GameProcess process, Instance instance, long startedAt) {
        int code;
        try {
            code = process.waitFor();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        }
        output.add("[FF777] " + I18n.t("log.exited", code));
        afterGame(instance.name, startedAt, System.currentTimeMillis());
        boolean[] byUser = new boolean[1];
        try {
            SwingUtilities.invokeAndWait(() -> {
                byUser[0] = stopRequested;
                game = null;
                runningInstance = null;
                for (Listener l : listeners) l.gameStateChanged();
                for (Listener l : listeners) l.gameExited(code, byUser[0]);
            });
        } catch (Exception e) {
            return;
        }
        if (code == 0 || byUser[0]) return;
        List<String> lines;
        synchronized (gameLines) {
            lines = new ArrayList<>(gameLines);
        }
        CrashReport report = CrashAnalyzer.analyze(launcher.instances.gameDir(instance), startedAt, lines, code,
                instance.memoryMb);
        SwingUtilities.invokeLater(() -> {
            for (Listener l : listeners) l.crashed(instance.name, report);
        });
    }

    public void stopGame() {
        if (game != null) {
            stopRequested = true;
            game.stop();
        }
    }

    // ---- play time and world backups ------------------------------------------------------------------------

    /** Adds the session to the instance's play time and backs up the worlds that changed (on the install thread). */
    private void afterGame(String name, long startedAt, long endedAt) {
        long seconds = Math.max(0, (endedAt - startedAt) / 1000);
        boolean backups = settings.worldBackups;
        int keep = settings.backupKeep;
        worker.submit(() -> {
            try {
                Instance i = launcher.instances.load(name);
                i.playSeconds += seconds;
                i.lastPlayed = endedAt;
                launcher.instances.save(i);
            } catch (IOException e) {
                output.add("[FF777] WARNING: " + e.getMessage());
            }
            if (seconds > 0) {
                try {
                    PlayLog log = PlayLog.load(playLogFile());
                    log.record(name, startedAt, endedAt, ZoneId.systemDefault());
                    log.save();
                } catch (IOException e) {
                    output.add("[FF777] WARNING: " + e.getMessage());
                }
            }
            int saved = 0;
            if (backups) {
                try {
                    Instance i = launcher.instances.load(name);
                    Path dir = backupsDir(i);
                    for (Path world : WorldBackups.changedWorlds(launcher.instances.gameDir(i), startedAt)) {
                        WorldBackups.Backup b = WorldBackups.backup(world, dir, endedAt);
                        WorldBackups.prune(dir, b.key(), keep);
                        saved++;
                    }
                } catch (IOException e) {
                    output.add("[FF777] WARNING: " + I18n.t("backup.failed", e.getMessage()));
                }
            }
            int count = saved;
            SwingUtilities.invokeLater(() -> {
                reloadInstances();
                if (count > 0) for (Listener l : listeners) l.notice(I18n.t("notice.backedUp", count, name), false);
            });
        });
    }

    // ---- log sharing ------------------------------------------------------------------------------------------

    /** Hides tokens, account names, UUIDs, e-mail and IP addresses and the home folder in a log. */
    public LogRedactor redactor() {
        List<String> names = new ArrayList<>();
        for (AccountManager.SavedAccount a : accounts.accounts()) names.add(a.name());
        // The default offline name is a common word in logs ("Player joined"), so only a chosen one is hidden.
        if (!"Player".equalsIgnoreCase(settings.offlineName)) names.add(settings.offlineName);
        names.add(System.getProperty("user.name"));
        return LogRedactor.forCurrentUser(names);
    }

    /** Sends the log (cleaned again before sending) to mclo.gs; {@code onDone} gets the page address. */
    public void uploadLog(String log, Consumer<String> onDone, Consumer<Exception> onError) {
        LogRedactor redactor = redactor();
        lookup(() -> new LogUpload(launcher.http()).upload(log, redactor), onDone, onError);
    }

    /** Daily play time per instance, kept on this computer only. */
    public Path playLogFile() {
        return launcher.home.root.resolve("play-log.json");
    }

    /** Reads the play log in the background for the statistics page. */
    public void playLog(Consumer<PlayLog> onRead) {
        lookup(() -> PlayLog.load(playLogFile()), onRead, e -> fail(I18n.t("error.stats"), e));
    }

    public Path backupsDir(Instance instance) {
        return launcher.instances.dir(instance.name).resolve("backups");
    }

    public List<WorldBackups.Backup> backups(Instance instance) {
        try {
            return WorldBackups.list(backupsDir(instance));
        } catch (IOException e) {
            return List.of();
        }
    }

    /** Backs up every world of the instance now. */
    public void backupNow(Instance instance, Runnable onDone) {
        int keep = settings.backupKeep;
        change(instance, I18n.t("status.backingUp", instance.name), i -> {
            int n = 0;
            for (Path world : WorldBackups.changedWorlds(launcher.instances.gameDir(i), -1)) {
                WorldBackups.Backup b = WorldBackups.backup(world, backupsDir(i), System.currentTimeMillis());
                WorldBackups.prune(backupsDir(i), b.key(), keep);
                n++;
            }
            return n;
        }, n -> {
            for (Listener l : listeners) l.notice(I18n.t("notice.backedUp", n, instance.name), false);
            if (onDone != null) onDone.run();
        }, I18n.t("error.backup"));
    }

    /** Unpacks a backup as a new world next to the others (never over an existing world). */
    public void restoreBackup(Instance instance, WorldBackups.Backup backup, Runnable onDone) {
        String when = new java.text.SimpleDateFormat("yyyy-MM-dd HH.mm").format(new java.util.Date(backup.time()));
        String suffix = I18n.t("backup.restoredSuffix", when);
        change(instance, null, i -> WorldBackups.restore(backup, launcher.instances.gameDir(i).resolve("saves"), suffix,
                        "(restored " + when + ")"),
                world -> {
                    for (Listener l : listeners) l.notice(I18n.t("notice.restored", world.getFileName().toString()), false);
                    if (onDone != null) onDone.run();
                }, I18n.t("error.restore"));
    }

    // ---- modpacks ---------------------------------------------------------------------------------------------

    /** Writes the instance as a Modrinth pack (.mrpack). */
    public void exportPack(Instance instance, Path out, boolean includeOptions) {
        if (busy() || instance == null) return;
        setBusy(I18n.t("status.exporting", instance.name));
        worker.submit(() -> {
            try {
                Instance i = launcher.instances.load(instance.name);
                Mrpack.ExportResult r = Mrpack.export(i, launcher.instances.gameDir(i), new ModrinthClient(launcher.http()), out,
                        includeOptions, uiProgress());
                SwingUtilities.invokeLater(() -> {
                    setBusy(null);
                    for (Listener l : listeners) {
                        l.notice(I18n.t("notice.exported", out.getFileName().toString(), r.linked(), r.embedded()), false);
                    }
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> {
                    setBusy(null);
                    fail(I18n.t("error.export"), e);
                });
            }
        });
    }

    /** Reads a pack's index (in the background) so the player can see what it asks for before importing. */
    public void readPack(Path file, Consumer<Mrpack.Pack> onRead) {
        lookup(() -> Mrpack.read(file), onRead, e -> fail(I18n.t("error.import"), e));
    }

    /** Creates a new instance from a Modrinth pack. */
    public void importPack(Path file, Mrpack.Pack pack, String name) {
        if (busy()) return;
        if (launcher.instances.exists(name)) {
            fail(I18n.t("error.import"), new IOException(I18n.t("import.exists", name)));
            return;
        }
        setBusy(I18n.t("status.importing", name));
        Integer memory = settings.memoryMb;
        worker.submit(() -> {
            try {
                FF777Launcher.InstallRequest request = new FF777Launcher.InstallRequest();
                request.name = name;
                request.gameVersion = pack.gameVersion();
                request.loader = pack.loader();
                request.loaderVersion = pack.loaderVersion();
                request.mods = List.of(); // the pack says which mods it wants
                request.memoryMb = memory;
                Path bundled = BundledMods.extract(pack.gameVersion(), launcher.home.cache().resolve("bundled-mods"));
                if (bundled != null) request.loaderOnlyMods.add(bundled);
                Instance instance = launcher.install(request, uiProgress());
                Path gameDir = launcher.instances.gameDir(instance);
                List<String> written = Mrpack.apply(pack, file, gameDir, launcher.downloader(), uiProgress());
                recordPackFiles(instance, gameDir, written);
                launcher.instances.save(instance);
                applyFirstPreset(instance);
                SwingUtilities.invokeLater(() -> {
                    setBusy(null);
                    settings.selectedInstance = name;
                    saveSettings();
                    reloadInstances();
                    for (Listener l : listeners) l.notice(I18n.t("notice.imported", name), false);
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> {
                    setBusy(null);
                    reloadInstances();
                    fail(I18n.t("error.import"), e);
                });
            }
        });
    }

    /** Remembers which pack files came from Modrinth, so updates and the content page know them. */
    private void recordPackFiles(Instance instance, Path gameDir, List<String> written) throws IOException {
        Map<String, String> byHash = new HashMap<>();
        Map<String, ContentType> types = new HashMap<>();
        for (String path : written) {
            int slash = path.indexOf('/');
            if (slash < 0 || path.indexOf('/', slash + 1) >= 0) continue;
            ContentType type = null;
            for (ContentType t : ContentType.values()) {
                if (t.folder.equals(path.substring(0, slash)) && t.accepts(path.substring(slash + 1))) type = t;
            }
            if (type == null) continue;
            String hash = Hashing.hex(gameDir.resolve(path), "SHA-512");
            byHash.put(hash, path.substring(slash + 1));
            types.put(hash, type);
        }
        if (byHash.isEmpty()) return;
        Map<String, ModrinthClient.ModVersion> known;
        try {
            known = new ModrinthClient(launcher.http()).versionsByHash(byHash.keySet());
        } catch (IOException e) {
            known = Map.of();
        }
        for (Map.Entry<String, String> e : byHash.entrySet()) {
            if (instance.findFile(e.getValue()) != null) continue;
            Instance.InstalledMod mod = new Instance.InstalledMod();
            ContentType type = types.get(e.getKey());
            ModrinthClient.ModVersion v = known.get(e.getKey());
            mod.type = type == ContentType.MOD ? null : type.modrinthType;
            mod.fileName = e.getValue();
            mod.sha512 = e.getKey();
            if (v != null) {
                mod.source = "modrinth";
                mod.projectId = v.projectId();
                mod.versionId = v.versionId();
                mod.versionNumber = v.versionNumber();
                mod.versionType = v.versionType();
            } else {
                mod.source = "local";
                mod.projectId = e.getValue();
            }
            instance.mods.add(mod);
        }
    }

    // ---- launcher updates -------------------------------------------------------------------------------------

    private Updater.Release pendingUpdate;

    /** The newer release found by the last check, or null. */
    public Updater.Release pendingUpdate() {
        return pendingUpdate;
    }

    /** True when this build can install updates itself (it carries the release signing key). */
    public boolean canInstallUpdates() {
        return Updater.updatable(BuildInfo.VERSION) && UpdateKey.builtIn() != null;
    }

    /** Asks GitHub for a newer launcher. With {@code userAsked}, "up to date" and errors are reported too. */
    public void checkForUpdate(boolean userAsked) {
        if (!Updater.updatable(BuildInfo.VERSION)) {
            if (userAsked) notice(I18n.t("update.devBuild"));
            return;
        }
        lookup(() -> new Updater(launcher.http(), launcher.home).latest(), release -> {
            if (release == null) {
                if (userAsked) notice(I18n.t("update.noRelease"));
            } else if (Updater.compare(release.version(), BuildInfo.VERSION) > 0) {
                pendingUpdate = release;
                for (Listener l : listeners) l.updateAvailable(release);
            } else if (userAsked) {
                notice(I18n.t("update.upToDate", BuildInfo.VERSION));
            }
        }, e -> {
            if (userAsked) fail(I18n.t("error.updateCheck"), e);
        });
    }

    /** Downloads and verifies the release; it starts the next time the launcher opens. */
    public void installUpdate(Updater.Release release, Runnable onDone) {
        if (busy() || release == null) return;
        setBusy(I18n.t("status.updating.launcher", release.version()));
        worker.submit(() -> {
            try {
                new Updater(launcher.http(), launcher.home).install(release, UpdateKey.builtIn(), uiProgress());
                SwingUtilities.invokeLater(() -> {
                    setBusy(null);
                    for (Listener l : listeners) l.notice(I18n.t("notice.updateReady", release.version()), false);
                    if (onDone != null) onDone.run();
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> {
                    setBusy(null);
                    fail(I18n.t("error.update.launcher"), e);
                });
            }
        });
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

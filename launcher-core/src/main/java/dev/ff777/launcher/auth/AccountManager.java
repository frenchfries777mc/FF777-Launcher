package dev.ff777.launcher.auth;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.ff777.launcher.BuildInfo;
import dev.ff777.launcher.LauncherHome;
import dev.ff777.launcher.auth.secret.SecretStore;
import dev.ff777.launcher.launch.Account;
import dev.ff777.launcher.util.Http;
import dev.ff777.launcher.util.OsInfo;
import dev.ff777.launcher.version.Json;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * Microsoft accounts of this launcher. {@code accounts.json} holds what is not secret (profile name, skin URL,
 * which store holds the token); the Microsoft refresh token goes to a {@link SecretStore}. Minecraft tokens are
 * never written to disk: they are made again from the refresh token when needed.
 */
public final class AccountManager {
    /** A saved account. {@code store} names the {@link SecretStore} that holds its refresh token. */
    public record SavedAccount(UUID id, String name, String skinUrl, String store, long addedAt, long lastUsedAt,
                               String skinVariant) {
        public SavedAccount(UUID id, String name, String skinUrl, String store, long addedAt, long lastUsedAt) {
            this(id, name, skinUrl, store, addedAt, lastUsedAt, null);
        }
    }

    private static final long SESSION_MARGIN_MS = 10 * 60 * 1000L;

    private final Path file;
    private final Path secretsDir;
    private final OsInfo os;
    private final AuthConfig config;
    private final MicrosoftAuth microsoft;
    private final MinecraftLogin minecraft;
    private final SkinClient skins;
    private final Map<String, SecretStore> stores = new HashMap<>();
    private final Map<UUID, MinecraftSession> sessions = new HashMap<>();
    private final List<SavedAccount> accounts = new ArrayList<>();
    private UUID selected;
    private SecretStore preferred;

    public AccountManager(Path root, OsInfo os, Http http, AuthConfig config, Endpoints endpoints, MicrosoftAuth.Sleeper sleeper)
            throws IOException {
        this(root, os, http, config, endpoints, sleeper, null);
    }

    /** {@code store}, when given, replaces keyring detection (tests must never touch the real keyring). */
    AccountManager(Path root, OsInfo os, Http http, AuthConfig config, Endpoints endpoints, MicrosoftAuth.Sleeper sleeper,
                   SecretStore store) throws IOException {
        if (store != null) {
            this.preferred = store;
            this.stores.put(store.id(), store);
        }
        this.file = root.resolve("accounts.json");
        this.secretsDir = root.resolve("secrets");
        this.os = os;
        this.config = config;
        this.microsoft = new MicrosoftAuth(http, config, endpoints, sleeper);
        this.minecraft = new MinecraftLogin(http, endpoints);
        this.skins = new SkinClient(http, endpoints);
        load();
    }

    /** Uses the official Microsoft, Xbox and Minecraft services. */
    public static AccountManager official(LauncherHome home, OsInfo os) throws IOException {
        AuthConfig config = AuthConfig.load();
        return new AccountManager(home.root, os, new Http(BuildInfo.userAgent()), config, Endpoints.official(config), Thread::sleep);
    }

    public synchronized List<SavedAccount> accounts() {
        return List.copyOf(accounts);
    }

    public synchronized Optional<SavedAccount> selected() {
        return find(selected);
    }

    public synchronized Optional<SavedAccount> find(UUID id) {
        return accounts.stream().filter(a -> a.id().equals(id)).findFirst();
    }

    /** Finds an account by profile name (any case) or UUID, for the command line. */
    public synchronized Optional<SavedAccount> find(String nameOrId) {
        return accounts.stream()
                .filter(a -> a.name().equalsIgnoreCase(nameOrId) || a.id().toString().equalsIgnoreCase(nameOrId)
                        || a.id().toString().replace("-", "").equalsIgnoreCase(nameOrId))
                .findFirst();
    }

    public synchronized void select(UUID id) throws IOException {
        if (find(id).isEmpty()) throw new IllegalArgumentException("No such account");
        selected = id;
        save();
    }

    /** True when the account's token is kept in an OS-protected store rather than the plain file fallback. */
    public boolean securelyStored(SavedAccount account) {
        return !"file".equals(account.store());
    }

    /** First half of signing in: the code to show the player. */
    public DeviceCode beginLogin() throws IOException {
        return microsoft.requestDeviceCode();
    }

    /**
     * Second half: waits for the player, then signs in to Xbox and Minecraft, saves the account and selects it.
     * Signing in again with the same account replaces its saved token.
     */
    public SavedAccount finishLogin(DeviceCode code, BooleanSupplier cancelled, MinecraftLogin.StepListener steps) throws IOException {
        MicrosoftAuth.Tokens tokens = microsoft.awaitTokens(code, cancelled);
        if (tokens.refreshToken() == null) {
            throw new AuthException(AuthException.Reason.SERVICE_ERROR, "Microsoft returned no refresh token (offline_access missing)");
        }
        if (cancelled.getAsBoolean()) throw new AuthException(AuthException.Reason.CANCELLED, "Sign-in cancelled");
        MinecraftSession session = minecraft.login(tokens.accessToken(), steps);
        SecretStore store = preferredStore();
        store.put(key(session.profile().id()), tokens.refreshToken());
        long now = System.currentTimeMillis();
        SavedAccount account;
        synchronized (this) {
            Optional<SavedAccount> old = find(session.profile().id());
            if (old.isPresent() && !old.get().store().equals(store.id())) deleteSecret(old.get());
            account = new SavedAccount(session.profile().id(), session.profile().name(), session.profile().skinUrl(),
                    store.id(), old.map(SavedAccount::addedAt).orElse(now), now, session.profile().skinVariant());
            accounts.removeIf(a -> a.id().equals(account.id()));
            accounts.add(account);
            selected = account.id();
            sessions.put(account.id(), session);
            save();
        }
        return account;
    }

    /**
     * A Minecraft session for launching: reused while it has more than ten minutes left, otherwise made again
     * from the saved refresh token (which Microsoft may replace; the new one is saved).
     */
    public MinecraftSession session(UUID id, MinecraftLogin.StepListener steps) throws IOException {
        SavedAccount account;
        synchronized (this) {
            account = find(id).orElseThrow(() -> new IllegalArgumentException("No such account"));
            MinecraftSession cached = sessions.get(id);
            if (cached != null && cached.validFor(SESSION_MARGIN_MS)) {
                touch(account, cached.profile());
                return cached;
            }
        }
        SecretStore store = store(account.store());
        if (store == null) {
            throw new AuthException(AuthException.Reason.SIGN_IN_AGAIN, "The keyring that held this sign-in is not available");
        }
        String refreshToken = store.get(key(id)).orElseThrow(() ->
                new AuthException(AuthException.Reason.SIGN_IN_AGAIN, "No saved sign-in for this account"));
        MicrosoftAuth.Tokens tokens = microsoft.refresh(refreshToken);
        if (!tokens.refreshToken().equals(refreshToken)) store.put(key(id), tokens.refreshToken());
        MinecraftSession session = minecraft.login(tokens.accessToken(), steps);
        if (!session.profile().id().equals(id)) {
            throw new AuthException(AuthException.Reason.SIGN_IN_AGAIN, "The saved sign-in belongs to a different profile");
        }
        synchronized (this) {
            sessions.put(id, session);
            touch(account, session.profile());
        }
        return session;
    }

    /**
     * Uploads a new skin for a signed-in account (a PNG of 64×64 or 64×32 pixels) and saves the new skin address.
     * Offline accounts are not managed here, so they can never reach this.
     */
    public SavedAccount changeSkin(UUID id, byte[] png, SkinClient.Variant variant, MinecraftLogin.StepListener steps)
            throws IOException {
        SkinClient.checkSkin(png);
        MinecraftSession session = session(id, steps);
        return afterSkinChange(id, session, skins.upload(session.accessToken(), png, variant));
    }

    /** Goes back to the default skin. */
    public SavedAccount resetSkin(UUID id, MinecraftLogin.StepListener steps) throws IOException {
        MinecraftSession session = session(id, steps);
        return afterSkinChange(id, session, skins.reset(session.accessToken()));
    }

    private synchronized SavedAccount afterSkinChange(UUID id, MinecraftSession session, MinecraftProfile profile) {
        if (!profile.id().equals(id)) throw new IllegalStateException("The skin service answered for another profile");
        sessions.put(id, new MinecraftSession(profile, session.accessToken(), session.xuid(), session.expiresAtMillis()));
        SavedAccount account = find(id).orElseThrow(() -> new IllegalArgumentException("No such account"));
        touch(account, profile);
        return find(id).orElseThrow();
    }

    /** Signs out: forgets the account and deletes its saved token. */
    public void remove(UUID id) throws IOException {
        SavedAccount account;
        synchronized (this) {
            account = find(id).orElse(null);
            if (account == null) return;
            accounts.remove(account);
            sessions.remove(id);
            if (id.equals(selected)) selected = accounts.isEmpty() ? null : accounts.get(0).id();
            save();
        }
        deleteSecret(account);
    }

    /** What the game is started with. */
    public Account launchAccount(MinecraftSession session) {
        return Account.microsoft(session.profile().name(), session.profile().id(), session.accessToken(), session.xuid(), config.clientId());
    }

    // ---- internals ----------------------------------------------------------------------------------------------

    private void touch(SavedAccount account, MinecraftProfile profile) {
        SavedAccount updated = new SavedAccount(account.id(), profile.name(), profile.skinUrl(), account.store(),
                account.addedAt(), System.currentTimeMillis(), profile.skinVariant());
        int i = accounts.indexOf(account);
        if (i >= 0) accounts.set(i, updated);
        try {
            save();
        } catch (IOException ignored) {
            // Only the name, skin and last-used time; the next save writes them.
        }
    }

    private void deleteSecret(SavedAccount account) {
        SecretStore store = store(account.store());
        if (store == null) return;
        try {
            store.delete(key(account.id()));
        } catch (IOException ignored) {
            // The account is gone from the list; a leftover token in the keyring is harmless and expires.
        }
    }

    private synchronized SecretStore preferredStore() {
        if (preferred == null) {
            preferred = SecretStore.detect(os, secretsDir);
            stores.put(preferred.id(), preferred);
        }
        return preferred;
    }

    /** Whether new sign-ins will be kept in an OS-protected store. Probes the keyring on first call. */
    public boolean secureStorageAvailable() {
        return preferredStore().secure();
    }

    private synchronized SecretStore store(String id) {
        return stores.computeIfAbsent(id, k -> SecretStore.byId(k, os, secretsDir));
    }

    private static String key(UUID id) {
        return "msa:" + id.toString().replace("-", "");
    }

    private void load() throws IOException {
        if (!Files.isRegularFile(file)) return;
        JsonObject root;
        try {
            root = Json.read(file);
        } catch (IOException | RuntimeException e) {
            // A damaged file must not lock the player out: keep it for inspection and start with no accounts.
            Files.move(file, file.resolveSibling("accounts.json.broken"), StandardCopyOption.REPLACE_EXISTING);
            return;
        }
        JsonArray list = Json.array(root, "accounts");
        if (list != null) {
            for (JsonElement e : list) {
                if (!e.isJsonObject()) continue;
                JsonObject a = e.getAsJsonObject();
                try {
                    String skin = Json.string(a, "skinUrl");
                    String variant = Json.string(a, "skinVariant");
                    if (!"classic".equals(variant) && !"slim".equals(variant)) variant = null;
                    accounts.add(new SavedAccount(UUID.fromString(Json.string(a, "id")), Json.string(a, "name"),
                            MinecraftLogin.isTextureUrl(skin) ? skin : null, Json.string(a, "store"),
                            Json.number(a, "addedAt", 0), Json.number(a, "lastUsedAt", 0), variant));
                } catch (RuntimeException ignored) {
                    // Skip a damaged entry rather than losing the others.
                }
            }
        }
        accounts.removeIf(a -> a.name() == null || a.store() == null);
        String sel = Json.string(root, "selected");
        try {
            selected = sel == null ? null : UUID.fromString(sel);
        } catch (IllegalArgumentException e) {
            selected = null;
        }
        if (find(selected).isEmpty()) selected = accounts.isEmpty() ? null : accounts.get(0).id();
    }

    private void save() throws IOException {
        JsonObject root = new JsonObject();
        root.addProperty("version", 1);
        if (selected != null) root.addProperty("selected", selected.toString());
        JsonArray list = new JsonArray();
        for (SavedAccount a : accounts) {
            JsonObject o = new JsonObject();
            o.addProperty("id", a.id().toString());
            o.addProperty("name", a.name());
            if (a.skinUrl() != null) o.addProperty("skinUrl", a.skinUrl());
            if (a.skinVariant() != null) o.addProperty("skinVariant", a.skinVariant());
            o.addProperty("store", a.store());
            o.addProperty("addedAt", a.addedAt());
            o.addProperty("lastUsedAt", a.lastUsedAt());
            list.add(o);
        }
        root.add("accounts", list);
        Files.createDirectories(file.getParent());
        Path temp = file.resolveSibling("accounts.json.tmp");
        Files.writeString(temp, Json.GSON.toJson(root), StandardCharsets.UTF_8);
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
    }
}

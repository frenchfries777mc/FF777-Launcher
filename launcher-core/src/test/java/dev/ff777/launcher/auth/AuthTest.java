package dev.ff777.launcher.auth;

import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.ff777.launcher.auth.secret.FileSecretStore;
import dev.ff777.launcher.launch.Account;
import dev.ff777.launcher.launch.LaunchCommand;
import dev.ff777.launcher.util.Http;
import dev.ff777.launcher.util.OsInfo;
import dev.ff777.launcher.version.Json;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** The whole sign-in chain against a local server that answers like Microsoft, Xbox and Minecraft. */
class AuthTest {
    private static final UUID PROFILE = UUID.fromString("069a79f4-44e9-4726-a5be-fca90e38aaf5");
    private static final AuthConfig CONFIG = new AuthConfig("00000000-0000-0000-0000-000000000001", "unused", "XboxLive.signin offline_access");

    @TempDir
    Path dir;

    private HttpServer server;
    private String base;
    private final List<String> calls = new ArrayList<>();

    // What the fake services answer; tests change these.
    int pendingPolls = 1;
    String deviceError = null;
    String refreshError = null;
    String issuedRefresh = "rt-1";
    int xstsStatus = 200;
    long xstsXErr = 0;
    int minecraftStatus = 200;
    int profileStatus = 200;
    String lastRefreshUsed;
    String skinVariantSent;
    byte[] skinUploaded;
    int skinStatus = 200;
    boolean skinReset;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::handle);
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        // ISO-8859-1 keeps every byte (skin uploads are binary); the JSON in these tests is plain ASCII.
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.ISO_8859_1);
        calls.add(path);
        JsonObject out = new JsonObject();
        int status = 200;
        switch (path) {
            case "/ms/oauth2/v2.0/devicecode" -> {
                Map<String, String> f = form(body);
                assertEquals(CONFIG.clientId(), f.get("client_id"));
                assertEquals("XboxLive.signin offline_access", f.get("scope"));
                assertNull(f.get("client_secret"), "a public client never sends a secret");
                out.addProperty("device_code", "dc-secret");
                out.addProperty("user_code", "ABCD-EFGH");
                out.addProperty("verification_uri", "https://www.microsoft.com/link");
                out.addProperty("expires_in", 900);
                out.addProperty("interval", 5);
            }
            case "/ms/oauth2/v2.0/token" -> {
                Map<String, String> f = form(body);
                if (f.get("grant_type").equals("refresh_token")) {
                    lastRefreshUsed = f.get("refresh_token");
                    if (refreshError != null) {
                        status = 400;
                        out.addProperty("error", refreshError);
                        out.addProperty("error_description", "AADSTS70000: something; token=should-not-leak");
                    } else {
                        out.addProperty("access_token", "ms-access-2");
                        out.addProperty("refresh_token", issuedRefresh);
                    }
                } else {
                    assertEquals("dc-secret", f.get("device_code"));
                    if (deviceError != null) {
                        status = 400;
                        out.addProperty("error", deviceError);
                    } else if (pendingPolls-- > 0) {
                        status = 400;
                        out.addProperty("error", "authorization_pending");
                    } else {
                        out.addProperty("access_token", "ms-access");
                        out.addProperty("refresh_token", issuedRefresh);
                    }
                }
            }
            case "/xbl/user/authenticate" -> {
                JsonObject req = Json.parse(body).getAsJsonObject();
                String ticket = Json.string(Json.object(req, "Properties"), "RpsTicket");
                assertTrue(ticket.equals("d=ms-access") || ticket.equals("d=ms-access-2"), ticket);
                out.addProperty("Token", "xbl-token");
            }
            case "/xsts/xsts/authorize" -> {
                JsonObject req = Json.parse(body).getAsJsonObject();
                assertEquals("rp://api.minecraftservices.com/", Json.string(req, "RelyingParty"));
                assertEquals("xbl-token", Json.array(Json.object(req, "Properties"), "UserTokens").get(0).getAsString());
                status = xstsStatus;
                if (xstsStatus == 200) {
                    out.addProperty("Token", "xsts-token");
                    out.add("DisplayClaims", Json.parse("{\"xui\":[{\"uhs\":\"user-hash\"}]}"));
                } else {
                    out.addProperty("XErr", xstsXErr);
                }
            }
            case "/mc/authentication/login_with_xbox" -> {
                JsonObject req = Json.parse(body).getAsJsonObject();
                assertEquals("XBL3.0 x=user-hash;xsts-token", Json.string(req, "identityToken"));
                status = minecraftStatus;
                if (status == 200) {
                    out.addProperty("access_token", jwt("{\"xuid\":\"2535400000000000\"}"));
                    out.addProperty("expires_in", 86400);
                }
            }
            case "/mc/minecraft/profile" -> {
                assertTrue(ex.getRequestHeaders().getFirst("Authorization").startsWith("Bearer ey"));
                status = profileStatus;
                if (status == 200) {
                    out.addProperty("id", PROFILE.toString().replace("-", ""));
                    out.addProperty("name", "Ff777Player");
                    out.add("skins", Json.parse("[{\"state\":\"ACTIVE\",\"url\":\"https://textures.minecraft.net/texture/abc\"}]"));
                }
            }
            case "/mc/minecraft/profile/skins" -> {
                assertEquals("POST", ex.getRequestMethod());
                assertTrue(ex.getRequestHeaders().getFirst("Authorization").startsWith("Bearer ey"));
                String type = ex.getRequestHeaders().getFirst("Content-Type");
                assertTrue(type.startsWith("multipart/form-data; boundary="), type);
                byte[] raw = body.getBytes(StandardCharsets.ISO_8859_1);
                skinVariantSent = body.contains("name=\"variant\"\r\n\r\nslim") ? "slim"
                        : body.contains("name=\"variant\"\r\n\r\nclassic") ? "classic" : "?";
                skinUploaded = raw;
                status = skinStatus;
                if (status == 200) skinProfile(out, "https://textures.minecraft.net/texture/new", skinVariantSent.toUpperCase());
            }
            case "/mc/minecraft/profile/skins/active" -> {
                assertEquals("DELETE", ex.getRequestMethod());
                skinReset = true;
                skinProfile(out, "https://textures.minecraft.net/texture/default", "CLASSIC");
            }
            default -> status = 404;
        }
        byte[] bytes = out.toString().getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(status, bytes.length);
        ex.getResponseBody().write(bytes);
        ex.close();
    }

    private static void skinProfile(JsonObject out, String url, String variant) throws IOException {
        out.addProperty("id", PROFILE.toString().replace("-", ""));
        out.addProperty("name", "Ff777Player");
        out.add("skins", Json.parse("[{\"state\":\"ACTIVE\",\"url\":\"" + url + "\",\"variant\":\"" + variant + "\"}]"));
    }

    /** A PNG header with the given size: enough for the size check, which reads only the IHDR chunk. */
    static byte[] png(int width, int height) {
        byte[] b = new byte[64];
        byte[] head = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 13, 'I', 'H', 'D', 'R'};
        System.arraycopy(head, 0, b, 0, head.length);
        b[16] = (byte) (width >> 24); b[17] = (byte) (width >> 16); b[18] = (byte) (width >> 8); b[19] = (byte) width;
        b[20] = (byte) (height >> 24); b[21] = (byte) (height >> 16); b[22] = (byte) (height >> 8); b[23] = (byte) height;
        b[40] = (byte) 0xC3; // a byte that is not valid UTF-8 on its own, to check the upload stays binary
        return b;
    }

    private static Map<String, String> form(String body) {
        Map<String, String> out = new HashMap<>();
        for (String pair : body.split("&")) {
            String[] kv = pair.split("=", 2);
            out.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8), URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
        }
        return out;
    }

    private static String jwt(String payload) {
        Base64.Encoder b64 = Base64.getUrlEncoder().withoutPadding();
        return b64.encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8)) + "."
                + b64.encodeToString(payload.getBytes(StandardCharsets.UTF_8)) + ".sig";
    }

    private AccountManager manager() throws IOException {
        Endpoints endpoints = new Endpoints(base + "/ms", base + "/xbl", base + "/xsts", base + "/mc");
        return new AccountManager(dir, OsInfo.current(), new Http("FF777-Test"), CONFIG, endpoints, ms -> { },
                new FileSecretStore(dir.resolve("secrets")));
    }

    private AccountManager.SavedAccount signIn(AccountManager m) throws IOException {
        DeviceCode code = m.beginLogin();
        assertEquals("ABCD-EFGH", code.userCode());
        assertFalse(code.toString().contains("dc-secret"));
        List<MinecraftLogin.Step> steps = new ArrayList<>();
        AccountManager.SavedAccount a = m.finishLogin(code, () -> false, steps::add);
        assertEquals(List.of(MinecraftLogin.Step.XBOX, MinecraftLogin.Step.MINECRAFT, MinecraftLogin.Step.PROFILE), steps);
        return a;
    }

    @Test
    void signsInSavesAccountAndLaunchesWithIt() throws IOException {
        AccountManager m = manager();
        AccountManager.SavedAccount a = signIn(m);
        assertEquals("Ff777Player", a.name());
        assertEquals(PROFILE, a.id());
        assertEquals("https://textures.minecraft.net/texture/abc", a.skinUrl());
        assertEquals(a, m.selected().orElseThrow());
        assertFalse(m.securelyStored(a), "the file fallback is reported as not secure");

        // Only the refresh token is saved, and only in the secret store, not in accounts.json.
        String json = Files.readString(dir.resolve("accounts.json"));
        assertFalse(json.contains("rt-1") || json.contains("ms-access") || json.contains("ey"), json);
        assertEquals("rt-1", Files.readString(dir.resolve("secrets/msa_069a79f444e94726a5befca90e38aaf5.secret")));

        // The session from sign-in is reused for launching without asking the services again.
        int before = calls.size();
        Account account = m.launchAccount(m.session(a.id(), s -> { }));
        assertEquals(before, calls.size());
        assertEquals("msa", account.userType());
        assertEquals("2535400000000000", account.xuid());
        assertEquals(CONFIG.clientId(), account.clientId());
        assertFalse(account.toString().contains(account.accessToken()));
    }

    @Test
    void laterLaunchRefreshesAndSavesTheRotatedToken() throws IOException {
        signIn(manager());
        issuedRefresh = "rt-2";
        AccountManager fresh = manager(); // a new launcher start: nothing cached
        AccountManager.SavedAccount a = fresh.selected().orElseThrow();
        MinecraftSession session = fresh.session(a.id(), s -> { });
        assertEquals("rt-1", lastRefreshUsed);
        assertEquals("Ff777Player", session.profile().name());
        assertEquals("rt-2", Files.readString(dir.resolve("secrets/msa_069a79f444e94726a5befca90e38aaf5.secret")));
    }

    @Test
    void revokedSignInAsksToSignInAgainWithoutLeakingDetails() throws IOException {
        signIn(manager());
        refreshError = "invalid_grant";
        AccountManager fresh = manager();
        AuthException e = assertThrows(AuthException.class,
                () -> fresh.session(fresh.selected().orElseThrow().id(), s -> { }));
        assertEquals(AuthException.Reason.SIGN_IN_AGAIN, e.reason);

        refreshError = "invalid_client";
        e = assertThrows(AuthException.class, () -> fresh.session(fresh.selected().orElseThrow().id(), s -> { }));
        assertEquals(AuthException.Reason.SERVICE_ERROR, e.reason);
        assertTrue(e.getMessage().contains("AADSTS70000"), e.getMessage());
        assertFalse(e.getMessage().contains("should-not-leak"), e.getMessage());
    }

    @Test
    void unapprovedAppIsRecognised() throws IOException {
        minecraftStatus = 403;
        AccountManager m = manager();
        AuthException e = assertThrows(AuthException.class, () -> signIn(m));
        assertEquals(AuthException.Reason.APP_NOT_APPROVED, e.reason);
        assertTrue(m.accounts().isEmpty(), "nothing is saved when sign-in fails");
        assertFalse(Files.exists(dir.resolve("secrets/msa_069a79f444e94726a5befca90e38aaf5.secret")));
    }

    @Test
    void xboxErrorsBecomeReasons() throws IOException {
        xstsStatus = 401;
        Map<Long, AuthException.Reason> cases = Map.of(
                2148916233L, AuthException.Reason.NO_XBOX_ACCOUNT,
                2148916235L, AuthException.Reason.XBOX_UNAVAILABLE,
                2148916236L, AuthException.Reason.ADULT_VERIFICATION,
                2148916237L, AuthException.Reason.ADULT_VERIFICATION,
                2148916238L, AuthException.Reason.CHILD_ACCOUNT,
                1L, AuthException.Reason.SERVICE_ERROR);
        for (Map.Entry<Long, AuthException.Reason> c : cases.entrySet()) {
            xstsXErr = c.getKey();
            pendingPolls = 0;
            AuthException e = assertThrows(AuthException.class, () -> signIn(manager()));
            assertEquals(c.getValue(), e.reason, "XErr " + c.getKey());
        }
    }

    @Test
    void accountWithoutJavaEditionIsNotOwned() throws IOException {
        profileStatus = 404;
        AuthException e = assertThrows(AuthException.class, () -> signIn(manager()));
        assertEquals(AuthException.Reason.NOT_OWNED, e.reason);
    }

    @Test
    void declinedAndCancelledSignIns() throws IOException {
        AccountManager m = manager();
        deviceError = "authorization_declined";
        AuthException e = assertThrows(AuthException.class, () -> m.finishLogin(m.beginLogin(), () -> false, s -> { }));
        assertEquals(AuthException.Reason.DECLINED, e.reason);

        deviceError = null;
        e = assertThrows(AuthException.class, () -> m.finishLogin(m.beginLogin(), () -> true, s -> { }));
        assertEquals(AuthException.Reason.CANCELLED, e.reason);
    }

    @Test
    void signingOutDeletesTheToken() throws IOException {
        AccountManager m = manager();
        AccountManager.SavedAccount a = signIn(m);
        m.remove(a.id());
        assertTrue(m.accounts().isEmpty());
        assertTrue(m.selected().isEmpty());
        assertFalse(Files.exists(dir.resolve("secrets/msa_069a79f444e94726a5befca90e38aaf5.secret")));
        assertTrue(manager().accounts().isEmpty(), "the removal is saved");
    }

    @Test
    void fileStoreIsPrivateToTheUser() throws IOException {
        FileSecretStore store = new FileSecretStore(dir.resolve("s"));
        store.put("msa:abc", "secret");
        assertEquals("secret", store.get("msa:abc").orElseThrow());
        if (Files.getFileStore(dir).supportsFileAttributeView("posix")) {
            assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(dir.resolve("s/msa_abc.secret"))));
            assertEquals("rwx------", PosixFilePermissions.toString(Files.getPosixFilePermissions(dir.resolve("s"))));
        }
        assertThrows(IllegalArgumentException.class, () -> store.put("../evil", "x"));
        store.delete("msa:abc");
        assertTrue(store.get("msa:abc").isEmpty());
    }

    @Test
    void smallParsers() throws IOException {
        assertEquals("0", MinecraftLogin.xuid("not-a-jwt"));
        assertEquals("0", MinecraftLogin.xuid(jwt("{\"xuid\":\"12; rm -rf\"}")));
        assertEquals(PROFILE, MinecraftLogin.parseUuid("069a79f444e94726a5befca90e38aaf5"));
        assertThrows(AuthException.class, () -> MinecraftLogin.parseUuid("../../x"));
        assertTrue(MinecraftLogin.isTextureUrl("http://textures.minecraft.net/texture/1"));
        assertFalse(MinecraftLogin.isTextureUrl("https://textures.minecraft.net.evil.com/texture/1"));
        assertFalse(MinecraftLogin.isTextureUrl("file:///etc/passwd"));
    }

    @Test
    void gameOutputHidesTheToken() {
        LaunchCommand command = new LaunchCommand(List.of("java", "--accessToken", "eyJsecret.token.value"), dir, "eyJsecret.token.value");
        assertEquals("(Session ID is token:<hidden>:abc)", command.mask("(Session ID is token:eyJsecret.token.value:abc)"));
        assertFalse(command.toString().contains("eyJsecret"));
    }

    @Test
    void skinChangeUploadsThePngAndSavesTheNewSkin() throws IOException {
        AccountManager m = manager();
        AccountManager.SavedAccount a = signIn(m);
        byte[] skin = png(64, 64);
        AccountManager.SavedAccount changed = m.changeSkin(a.id(), skin, SkinClient.Variant.SLIM, s -> { });
        assertEquals("slim", skinVariantSent);
        assertEquals("https://textures.minecraft.net/texture/new", changed.skinUrl());
        assertEquals("slim", changed.skinVariant());
        String sent = new String(skinUploaded, StandardCharsets.ISO_8859_1);
        assertTrue(sent.contains(new String(skin, StandardCharsets.ISO_8859_1)), "the PNG bytes are sent unchanged");
        assertTrue(sent.contains("filename=\"skin.png\"\r\nContent-Type: image/png"));
        // Saved for the next start, and the cached session knows the new skin.
        AccountManager fresh = manager();
        assertEquals("slim", fresh.selected().orElseThrow().skinVariant());
        assertEquals("https://textures.minecraft.net/texture/new", m.session(a.id(), s -> { }).profile().skinUrl());

        AccountManager.SavedAccount reset = m.resetSkin(a.id(), s -> { });
        assertTrue(skinReset);
        assertEquals("classic", reset.skinVariant());
        assertEquals("https://textures.minecraft.net/texture/default", reset.skinUrl());
    }

    @Test
    void badSkinsAreRefusedBeforeOrBySending() throws IOException {
        AccountManager m = manager();
        AccountManager.SavedAccount a = signIn(m);
        int before = calls.size();
        assertThrows(SkinClient.SkinException.class, () -> m.changeSkin(a.id(), png(128, 128), SkinClient.Variant.CLASSIC, s -> { }));
        assertThrows(SkinClient.SkinException.class, () -> m.changeSkin(a.id(), "GIF89a".getBytes(), SkinClient.Variant.CLASSIC, s -> { }));
        assertThrows(SkinClient.SkinException.class, () -> m.changeSkin(a.id(), new byte[SkinClient.MAX_BYTES + 1], SkinClient.Variant.CLASSIC, s -> { }));
        assertEquals(before, calls.size(), "nothing was sent for files that are not skins");
        SkinClient.checkSkin(png(64, 32));

        skinStatus = 400;
        assertThrows(SkinClient.SkinException.class, () -> m.changeSkin(a.id(), png(64, 64), SkinClient.Variant.CLASSIC, s -> { }));
        skinStatus = 401;
        AuthException e = assertThrows(AuthException.class, () -> m.changeSkin(a.id(), png(64, 64), SkinClient.Variant.CLASSIC, s -> { }));
        assertEquals(AuthException.Reason.SIGN_IN_AGAIN, e.reason);
    }

    @Test
    void profileParserReadsTheActiveSkinVariant() throws IOException {
        JsonObject body = Json.parse("{\"id\":\"069a79f444e94726a5befca90e38aaf5\",\"name\":\"P\",\"skins\":["
                + "{\"state\":\"INACTIVE\",\"url\":\"https://textures.minecraft.net/texture/old\",\"variant\":\"CLASSIC\"},"
                + "{\"state\":\"ACTIVE\",\"url\":\"https://textures.minecraft.net/texture/cur\",\"variant\":\"SLIM\"}]}").getAsJsonObject();
        MinecraftProfile p = MinecraftLogin.parseProfile(body);
        assertEquals("https://textures.minecraft.net/texture/cur", p.skinUrl());
        assertEquals("slim", p.skinVariant());
        JsonObject evil = Json.parse("{\"id\":\"069a79f444e94726a5befca90e38aaf5\",\"name\":\"P\",\"skins\":["
                + "{\"state\":\"ACTIVE\",\"url\":\"https://evil.example/x.png\",\"variant\":\"WIDE\"}]}").getAsJsonObject();
        assertNull(MinecraftLogin.parseProfile(evil).skinUrl());
        assertNull(MinecraftLogin.parseProfile(evil).skinVariant());
    }
}

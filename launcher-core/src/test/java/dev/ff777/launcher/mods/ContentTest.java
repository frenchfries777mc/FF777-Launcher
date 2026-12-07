package dev.ff777.launcher.mods;

import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.ff777.launcher.LauncherHome;
import dev.ff777.launcher.instance.Instance;
import dev.ff777.launcher.instance.InstanceStore;
import dev.ff777.launcher.perf.PresetApplier;
import dev.ff777.launcher.util.Downloader;
import dev.ff777.launcher.util.Hashing;
import dev.ff777.launcher.util.Http;
import dev.ff777.launcher.util.ProgressListener;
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
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Content management against a local stand-in for Modrinth. */
class ContentTest {
    @TempDir
    Path root;
    private HttpServer server;
    private String base;
    private final Map<String, byte[]> files = new HashMap<>();
    /** Project id or slug to its version list JSON. */
    private final Map<String, String> versions = new HashMap<>();
    private final List<String> requests = new ArrayList<>();
    private String versionFiles = "{}";
    private String versionFilesUpdate = "{}";
    private ContentManager content;
    private InstanceStore store;
    private Instance instance;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::handle);
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();
        Http http = new Http("FF777-Launcher/test");
        LauncherHome home = new LauncherHome(root);
        store = new InstanceStore(home);
        content = new ContentManager(store, new ModrinthClient(http, base + "/v2"), new Downloader(http, 2));
        instance = new Instance();
        instance.name = "test";
        instance.gameVersion = "1.20.4";
        instance.loader = "fabric";
        store.save(instance);
        Files.createDirectories(store.gameDir(instance));
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String query = ex.getRequestURI().getRawQuery() == null ? "" : URLDecoder.decode(ex.getRequestURI().getRawQuery(), StandardCharsets.UTF_8);
        requests.add(ex.getRequestMethod() + " " + path + (query.isEmpty() ? "" : "?" + query));
        byte[] body;
        int status = 200;
        if (path.startsWith("/files/")) {
            body = files.get(path.substring(7));
        } else if (path.matches("/v2/project/[^/]+/version")) {
            String project = path.split("/")[3];
            String list = versions.get(project);
            // The real API filters by loader; the shader stand-in only answers for Iris.
            if (list != null && project.equals("bsl") && !query.contains("\"iris\"")) list = "[]";
            body = list == null ? null : list.getBytes(StandardCharsets.UTF_8);
        } else if (path.equals("/v2/version_files")) {
            body = versionFiles.getBytes(StandardCharsets.UTF_8);
        } else if (path.equals("/v2/version_files/update")) {
            String req = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(JsonParser.parseString(req).getAsJsonObject().has("game_versions"));
            body = versionFilesUpdate.getBytes(StandardCharsets.UTF_8);
        } else {
            body = null;
        }
        if (body == null) {
            status = 404;
            body = "{}".getBytes(StandardCharsets.UTF_8);
        }
        ex.sendResponseHeaders(status, body.length);
        ex.getResponseBody().write(body);
        ex.close();
    }

    static String sha512(byte[] data) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-512").digest(data));
    }

    /** Serves a file and returns the version JSON for it. */
    private String version(String id, String project, String type, String fileName, String data, String... requiredDeps) throws Exception {
        byte[] bytes = data.getBytes(StandardCharsets.UTF_8);
        files.put(fileName, bytes);
        StringBuilder deps = new StringBuilder();
        for (String d : requiredDeps) {
            if (!deps.isEmpty()) deps.append(',');
            deps.append("{\"project_id\":\"").append(d).append("\",\"dependency_type\":\"required\"}");
        }
        return "{\"id\":\"" + id + "\",\"project_id\":\"" + project + "\",\"version_number\":\"" + id + "\",\"version_type\":\"" + type + "\","
                + "\"files\":[{\"filename\":\"" + fileName + "\",\"url\":\"" + base + "/files/" + fileName + "\",\"primary\":true,"
                + "\"size\":" + bytes.length + ",\"hashes\":{\"sha512\":\"" + sha512(bytes) + "\"}}],"
                + "\"dependencies\":[" + deps + "]}";
    }

    private static final ProgressListener QUIET = new ProgressListener() {
        @Override
        public void stage(String name) {
        }

        @Override
        public void progress(long done, long total) {
        }

        @Override
        public void warn(String message) {
        }

        @Override
        public void info(String message) {
        }
    };

    private PresetApplier.GameInfo game() {
        return new PresetApplier.GameInfo("1.20.4", 3700, false);
    }

    @Test
    void shaderInstallBringsIrisAndItsDependency() throws Exception {
        versions.put("bsl", "[" + version("BSL1", "Q1vvjJYV", "release", "BSL_v10.zip", "shader") + "]");
        versions.put("iris", "[" + version("IRIS1", "YL57xq9U", "release", "iris-1.7.jar", "iris", "AANobbMI") + "]");
        versions.put("AANobbMI", "[" + version("SOD1", "AANobbMI", "release", "sodium-0.5.jar", "sodium") + "]");

        List<ModrinthClient.ModVersion> written = content.install(instance, ContentType.SHADER, "bsl", "BSL Shaders", QUIET);
        assertEquals("BSL_v10.zip", written.get(0).fileName(), "the requested pack comes first");
        assertEquals(3, written.size());
        Path game = store.gameDir(instance);
        assertTrue(Files.isRegularFile(game.resolve("shaderpacks/BSL_v10.zip")));
        assertTrue(Files.isRegularFile(game.resolve("mods/iris-1.7.jar")));
        assertTrue(Files.isRegularFile(game.resolve("mods/sodium-0.5.jar")));

        Instance saved = store.load("test");
        Instance.InstalledMod pack = saved.findMod("Q1vvjJYV");
        assertEquals("shader", pack.type);
        assertEquals("BSL Shaders", pack.title);
        assertNull(saved.findMod("YL57xq9U").type, "Iris is a mod");
        assertFalse(saved.hasModFile("bsl"), "shader packs do not count as mods");

        List<ContentManager.Entry> shaders = content.list(saved, ContentType.SHADER);
        assertEquals(1, shaders.size());
        assertEquals("BSL Shaders", shaders.get(0).title());
        assertTrue(shaders.get(0).fromModrinth());
        assertFalse(shaders.get(0).active());
        content.setShaderActive(saved, "BSL_v10.zip", true);
        assertTrue(content.list(saved, ContentType.SHADER).get(0).active());
        content.remove(saved, ContentType.SHADER, "BSL_v10.zip", game());
        assertNull(PresetApplier.activeShaderPack(game), "removing the pack in use turns shaders off");
        assertNull(store.load("test").findMod("Q1vvjJYV"));
    }

    @Test
    void dependencyAddedByHandIsNotDownloadedAgain() throws Exception {
        Path mods = Files.createDirectories(store.gameDir(instance).resolve("mods"));
        byte[] manual = "fabric api by hand".getBytes(StandardCharsets.UTF_8);
        Files.write(mods.resolve("fabric-api-manual.jar"), manual);
        versionFiles = "{\"" + sha512(manual) + "\":" + version("FAPI0", "P7dR8mSH", "release", "fabric-api-old.jar", "x") + "}";
        versions.put("coolmod", "[" + version("COOL1", "COOL", "release", "coolmod-1.0.jar", "cool", "P7dR8mSH") + "]");
        versions.put("P7dR8mSH", "[" + version("FAPI1", "P7dR8mSH", "release", "fabric-api-new.jar", "fapi") + "]");

        content.install(instance, ContentType.MOD, "coolmod", "Cool Mod", QUIET);
        assertTrue(Files.exists(mods.resolve("coolmod-1.0.jar")));
        assertFalse(Files.exists(mods.resolve("fabric-api-new.jar")), "two copies of Fabric API would stop the game");
        assertTrue(requests.stream().noneMatch(r -> r.contains("/project/P7dR8mSH/")));
    }

    @Test
    void disabledModsStayDisabledThroughUpdates() throws Exception {
        versions.put("coolmod", "[" + version("COOL1", "COOL", "release", "coolmod-1.0.jar", "cool v1") + "]");
        content.install(instance, ContentType.MOD, "coolmod", null, QUIET);
        Path mods = store.gameDir(instance).resolve("mods");
        content.setModEnabled(instance, "coolmod-1.0.jar", false);
        assertTrue(Files.exists(mods.resolve("coolmod-1.0.jar.disabled")));
        ContentManager.Entry entry = content.list(instance, ContentType.MOD).get(0);
        assertEquals("coolmod-1.0.jar", entry.fileName(), "entries use the enabled name");
        assertFalse(entry.active());

        String current = version("COOL1", "COOL", "release", "coolmod-1.0.jar", "cool v1");
        String beta = version("COOL3", "COOL", "beta", "coolmod-3.0-beta.jar", "cool v3");
        String hash = sha512("cool v1".getBytes(StandardCharsets.UTF_8));
        versionFiles = "{\"" + hash + "\":" + current + "}";
        versionFilesUpdate = "{\"" + hash + "\":" + beta + "}";
        assertTrue(content.checkUpdates(instance, ContentType.MOD).updates().isEmpty(), "release players are not moved to a beta");
        assertEquals("COOL", content.checkUpdates(instance, ContentType.MOD).known().get("coolmod-1.0.jar").projectId());

        String release = version("COOL2", "COOL", "release", "coolmod-2.0.jar", "cool v2");
        versionFilesUpdate = "{\"" + hash + "\":" + release + "}";
        ContentManager.UpdateCheck check = content.checkUpdates(instance, ContentType.MOD);
        assertEquals(1, check.updates().size());
        content.update(instance, ContentType.MOD, new ArrayList<>(check.updates().values()), game(), QUIET);
        assertFalse(Files.exists(mods.resolve("coolmod-1.0.jar.disabled")));
        assertTrue(Files.exists(mods.resolve("coolmod-2.0.jar.disabled")), "still disabled after the update");
        assertEquals("COOL2", store.load("test").findMod("COOL").versionId);
        assertEquals(1, content.list(instance, ContentType.MOD).size());
    }

    @Test
    void fileSwappedByHandIsReplacedTooOnUpdate() throws Exception {
        // Installed through the launcher, then the player swapped the jar for another build by hand.
        versions.put("coolmod", "[" + version("COOL1", "COOL", "release", "coolmod-1.0.jar", "cool v1") + "]");
        content.install(instance, ContentType.MOD, "coolmod", null, QUIET);
        Path mods = store.gameDir(instance).resolve("mods");
        Files.delete(mods.resolve("coolmod-1.0.jar"));
        byte[] wrong = "cool for another game".getBytes(StandardCharsets.UTF_8);
        Files.write(mods.resolve("coolmod-9.0-other.jar"), wrong);

        String hash = sha512(wrong);
        versionFiles = "{\"" + hash + "\":" + version("COOL9", "COOL", "release", "coolmod-9.0-other.jar", "cool for another game") + "}";
        versionFilesUpdate = "{\"" + hash + "\":" + version("COOL1", "COOL", "release", "coolmod-1.0.jar", "cool v1") + "}";
        ContentManager.UpdateCheck check = content.checkUpdates(instance, ContentType.MOD);
        assertEquals(1, check.updates().size());
        content.update(instance, ContentType.MOD, new ArrayList<>(check.updates().values()), game(), QUIET);
        assertFalse(Files.exists(mods.resolve("coolmod-9.0-other.jar")), "the swapped file goes");
        assertTrue(Files.exists(mods.resolve("coolmod-1.0.jar")));
        assertEquals(1, store.load("test").mods.stream().filter(m -> "COOL".equals(m.projectId)).count());
        assertEquals(1, content.list(instance, ContentType.MOD).size());
    }

    @Test
    void updatingAHandAddedResourcePackReplacesItAndKeepsItOn() throws Exception {
        Path packs = Files.createDirectories(store.gameDir(instance).resolve("resourcepacks"));
        byte[] old = "faithful 1".getBytes(StandardCharsets.UTF_8);
        Files.write(packs.resolve("Faithful-1.zip"), old);
        content.setResourcePackActive(instance, game(), "Faithful-1.zip", true);
        String hash = sha512(old);
        versionFiles = "{\"" + hash + "\":" + version("F1", "FAITH", "release", "Faithful-1.zip", "faithful 1") + "}";
        versionFilesUpdate = "{\"" + hash + "\":" + version("F2", "FAITH", "release", "Faithful-2.zip", "faithful 2") + "}";
        ContentManager.UpdateCheck check = content.checkUpdates(instance, ContentType.RESOURCE_PACK);
        content.update(instance, ContentType.RESOURCE_PACK, new ArrayList<>(check.updates().values()), game(), QUIET);
        assertFalse(Files.exists(packs.resolve("Faithful-1.zip")));
        assertTrue(PresetApplier.resourcePackOn(store.gameDir(instance), "Faithful-2.zip"));
        assertFalse(PresetApplier.resourcePackOn(store.gameDir(instance), "Faithful-1.zip"));
    }

    @Test
    void whatEachInstanceCanUse() {
        Instance vanilla = new Instance();
        vanilla.loader = "none";
        vanilla.gameVersion = "1.20.4";
        assertEquals(ContentManager.Unsupported.NO_LOADER, ContentManager.unsupported(vanilla, ContentType.MOD));
        assertNull(ContentManager.unsupported(vanilla, ContentType.RESOURCE_PACK));
        Instance legacy = new Instance();
        legacy.loader = "legacy-fabric";
        legacy.gameVersion = "1.8.9";
        assertNull(ContentManager.unsupported(legacy, ContentType.MOD));
        assertEquals(ContentManager.Unsupported.NO_SHADER_LOADER, ContentManager.unsupported(legacy, ContentType.SHADER));
        assertNull(ContentManager.unsupported(instance, ContentType.SHADER));
    }

    @Test
    void searchResultsCarryGradesAndResolutions() {
        String json = """
                {"hits":[
                  {"project_id":"HVnmMxH1","slug":"complementary-reimagined","title":"Complementary Shaders - Reimagined",
                   "description":"A shader","author":"EminGT","icon_url":"https://cdn.modrinth.com/i.png","downloads":75163043,
                   "categories":["atmosphere","high","iris","low","medium","optifine","potato"],"featured_gallery":""},
                  {"project_id":"bad id!","title":"skipped"},
                  {"project_id":"RP1","slug":"faithful","title":"Faithful","categories":["32x","vanilla-like"],"downloads":5}
                ],"offset":20,"limit":20,"total_hits":672}""";
        ModrinthClient.SearchPage page = ModrinthClient.parseSearch(JsonParser.parseString(json).getAsJsonObject());
        assertEquals(2, page.hits().size());
        assertTrue(page.hasMore());
        ModrinthClient.SearchHit c = page.hits().get(0);
        assertEquals(ShaderGrade.POTATO, c.shaderGrade().lightest());
        assertEquals(ShaderGrade.HIGH, c.shaderGrade().heaviest());
        assertTrue(c.shaderGrade().fits(ShaderGrade.LOW));
        assertNull(c.featuredImage(), "blank images are dropped");
        assertEquals("32x", page.hits().get(1).resolution());
        assertFalse(page.hits().get(1).shaderGrade().known());
    }

    @Test
    void projectGalleryPutsTheFeaturedImageFirst() {
        String json = """
                {"id":"Q1vvjJYV","slug":"bsl-shaders","project_type":"shader","title":"BSL Shaders","description":"d",
                 "gallery":[{"url":"https://cdn.modrinth.com/a.png","featured":false,"ordering":0},
                            {"url":"https://cdn.modrinth.com/b.png","featured":true,"ordering":5}],
                 "game_versions":["1.20.4"],"loaders":["iris","optifine"],"license":{"id":"LicenseRef-BSL"}}""";
        ModrinthClient.Project p = ModrinthClient.parseProject(JsonParser.parseString(json).getAsJsonObject());
        assertEquals("https://cdn.modrinth.com/b.png", p.gallery().get(0).url());
        assertEquals("https://modrinth.com/shader/bsl-shaders", p.pageUrl());
        assertEquals("LicenseRef-BSL", p.license());
    }

    @Test
    void installRefusesProjectsWithoutAVersionForThisGame() {
        versions.put("nothing", "[]");
        assertThrows(ContentManager.NoCompatibleVersion.class,
                () -> content.install(instance, ContentType.RESOURCE_PACK, "nothing", null, QUIET));
        Instance vanilla = new Instance();
        vanilla.name = "v";
        vanilla.loader = "none";
        vanilla.gameVersion = "1.20.4";
        assertThrows(IOException.class, () -> content.install(vanilla, ContentType.MOD, "coolmod", null, QUIET));
    }

    @SuppressWarnings("unused")
    private static String hex(Path p) throws IOException {
        return Hashing.hex(p, "SHA-512");
    }
}

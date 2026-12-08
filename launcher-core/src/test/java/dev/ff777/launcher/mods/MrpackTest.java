package dev.ff777.launcher.mods;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import dev.ff777.launcher.instance.Instance;
import dev.ff777.launcher.util.Downloader;
import dev.ff777.launcher.util.Http;
import dev.ff777.launcher.util.ProgressListener;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MrpackTest {
    @TempDir
    Path root;
    private HttpServer server;
    private ModrinthClient modrinth;
    private String versionFiles = "{}";

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", ex -> {
            byte[] body = ex.getRequestURI().getPath().equals("/v2/version_files")
                    ? versionFiles.getBytes(StandardCharsets.UTF_8) : "{}".getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, body.length);
            ex.getResponseBody().write(body);
            ex.close();
        });
        server.start();
        modrinth = new ModrinthClient(new Http("FF777-Launcher/test"), "http://127.0.0.1:" + server.getAddress().getPort() + "/v2");
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void exportLinksModrinthFilesAndEmbedsTheRest() throws Exception {
        Path game = root.resolve("game");
        Files.createDirectories(game.resolve("mods"));
        Files.createDirectories(game.resolve("config"));
        byte[] sodium = "sodium jar".getBytes(StandardCharsets.UTF_8);
        Files.write(game.resolve("mods/sodium.jar"), sodium);
        Files.writeString(game.resolve("mods/my-own.jar"), "local jar");
        Files.writeString(game.resolve("mods/ff777-client-0.1.0.jar"), "ours");
        Files.writeString(game.resolve("config/sodium.json"), "{}");
        Files.writeString(game.resolve("options.txt"), "fov:90");
        String hash = ContentTest.sha512(sodium);
        versionFiles = "{\"" + hash + "\":{\"id\":\"v1\",\"project_id\":\"AANobbMI\",\"version_number\":\"1\",\"version_type\":\"release\","
                + "\"files\":[{\"filename\":\"sodium.jar\",\"url\":\"https://cdn.modrinth.com/data/AANobbMI/versions/v1/sodium.jar\","
                + "\"primary\":true,\"size\":" + sodium.length + ",\"hashes\":{\"sha512\":\"" + hash + "\"}}]}}";

        Instance instance = new Instance();
        instance.name = "Pack";
        instance.gameVersion = "1.20.4";
        instance.loader = "fabric";
        instance.loaderVersion = "0.16.0";
        Path out = root.resolve("out/Pack.mrpack");
        Mrpack.ExportResult result = Mrpack.export(instance, game, modrinth, out, false, ProgressListener.NONE);
        assertEquals(1, result.linked());
        assertEquals(2, result.embedded()); // my-own.jar and config/sodium.json
        assertEquals(List.of("mods/ff777-client-0.1.0.jar"), result.skipped());

        try (ZipFile zip = new ZipFile(out.toFile())) {
            assertNotNull(zip.getEntry("overrides/mods/my-own.jar"));
            assertNotNull(zip.getEntry("overrides/config/sodium.json"));
            assertNull(zip.getEntry("overrides/options.txt"));
            assertNull(zip.getEntry("overrides/mods/sodium.jar"));
            JsonObject index = JsonParser.parseString(new String(zip.getInputStream(zip.getEntry(Mrpack.INDEX)).readAllBytes(),
                    StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals("0.16.0", index.getAsJsonObject("dependencies").get("fabric-loader").getAsString());
        }

        Mrpack.Pack pack = Mrpack.read(out);
        assertEquals("1.20.4", pack.gameVersion());
        assertEquals("fabric", pack.loader());
        assertEquals(1, pack.files().size());
        assertEquals("mods/sodium.jar", pack.files().get(0).path());
        assertEquals(2, pack.overrides());

        // Overrides unpack without any download when the pack links nothing else.
        Mrpack.Pack overridesOnly = new Mrpack.Pack(pack.name(), null, pack.gameVersion(), pack.loader(), pack.loaderVersion(), List.of(), 2);
        Path target = root.resolve("imported");
        Mrpack.apply(overridesOnly, out, target, new Downloader(new Http("FF777-Launcher/test"), 1), ProgressListener.NONE);
        assertEquals("local jar", Files.readString(target.resolve("mods/my-own.jar")));
        assertEquals("{}", Files.readString(target.resolve("config/sodium.json")));
    }

    private Path pack(String index, String... overrides) throws IOException {
        Path file = root.resolve("p" + System.nanoTime() + ".mrpack");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(file))) {
            zip.putNextEntry(new ZipEntry(Mrpack.INDEX));
            zip.write(index.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            for (String o : overrides) {
                zip.putNextEntry(new ZipEntry(o));
                zip.write(1);
                zip.closeEntry();
            }
        }
        return file;
    }

    private static String index(String deps, String files) {
        return "{\"formatVersion\":1,\"game\":\"minecraft\",\"versionId\":\"1\",\"name\":\"x\",\"files\":[" + files + "],"
                + "\"dependencies\":{" + deps + "}}";
    }

    private static String file(String path, String url) {
        return "{\"path\":\"" + path + "\",\"hashes\":{\"sha1\":\"" + "a".repeat(40) + "\",\"sha512\":\"" + "b".repeat(128) + "\"},"
                + "\"downloads\":[\"" + url + "\"],\"fileSize\":10}";
    }

    @Test
    void readsLegacyFabricAndSkipsServerOnlyFiles() throws Exception {
        String serverOnly = "{\"path\":\"mods/server.jar\",\"env\":{\"client\":\"unsupported\"},\"hashes\":{\"sha1\":\"" + "a".repeat(40)
                + "\"},\"downloads\":[\"https://evil.example/x\"]}";
        Mrpack.Pack p = Mrpack.read(pack(index("\"minecraft\":\"1.8.9\",\"fabric-loader\":\"0.15.0\"", serverOnly)));
        assertEquals("legacy-fabric", p.loader());
        assertTrue(p.files().isEmpty());
    }

    @Test
    void refusesUnsafePacks() throws Exception {
        String mc = "\"minecraft\":\"1.20.4\"";
        // Paths that leave the game folder or write where packs have no business.
        assertThrows(IOException.class, () -> Mrpack.read(pack(index(mc, file("../../evil.jar", "https://cdn.modrinth.com/a")))));
        assertThrows(IOException.class, () -> Mrpack.read(pack(index(mc, file("mods/../../evil.jar", "https://cdn.modrinth.com/a")))));
        assertThrows(IOException.class, () -> Mrpack.read(pack(index(mc, file("saves/x/level.dat", "https://cdn.modrinth.com/a")))));
        assertThrows(IOException.class, () -> Mrpack.read(pack(index(mc, ""), "overrides/../evil.txt")));
        assertThrows(IOException.class, () -> Mrpack.read(pack(index(mc, ""), "overrides/bin/run.sh")));
        // Downloads only from the hosts the format allows, over https.
        assertThrows(IOException.class, () -> Mrpack.read(pack(index(mc, file("mods/a.jar", "https://evil.example/a.jar")))));
        assertThrows(IOException.class, () -> Mrpack.read(pack(index(mc, file("mods/a.jar", "http://cdn.modrinth.com/a.jar")))));
        // Loaders this launcher does not install.
        assertThrows(IOException.class, () -> Mrpack.read(pack(index(mc + ",\"forge\":\"49\"", ""))));
        assertFalse(Mrpack.allowedUrl("https://user@cdn.modrinth.com/a"));
        assertTrue(Mrpack.allowedUrl("https://cdn.modrinth.com/data/a/versions/b/c.jar"));
    }
}

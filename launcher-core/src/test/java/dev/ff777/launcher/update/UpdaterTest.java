package dev.ff777.launcher.update;

import com.google.gson.JsonParser;
import dev.ff777.launcher.LauncherHome;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UpdaterTest {
    @TempDir
    Path root;

    @Test
    void versionsCompareNumerically() {
        assertTrue(Updater.compare("0.10.0", "0.9.9") > 0);
        assertEquals(0, Updater.compare("1.2", "1.2.0"));
        assertTrue(Updater.compare("dev", "0.0.1") < 0);
        assertFalse(Updater.updatable("dev"));
        assertTrue(Updater.updatable("0.1.0"));
    }

    @Test
    void readsOnlyThisRepositorysAssets() throws Exception {
        String repo = "https://github.com/" + Updater.REPOSITORY + "/releases/download/v0.2.0/";
        String json = "{\"tag_name\":\"v0.2.0\",\"html_url\":\"https://github.com/" + Updater.REPOSITORY + "/releases/tag/v0.2.0\","
                + "\"assets\":[{\"name\":\"ff777-launcher-0.2.0.zip\",\"size\":123,\"browser_download_url\":\"" + repo + "ff777-launcher-0.2.0.zip\"},"
                + "{\"name\":\"ff777-launcher-0.2.0.zip.sig\",\"browser_download_url\":\"https://evil.example/x.sig\"}]}";
        Updater.Release r = Updater.parseRelease(JsonParser.parseString(json).getAsJsonObject());
        assertEquals("0.2.0", r.version());
        assertEquals(123, r.archiveSize());
        assertNull(r.signatureUrl());
        assertFalse(r.installable());
        assertThrows(java.io.IOException.class,
                () -> Updater.parseRelease(JsonParser.parseString("{\"tag_name\":\"latest\"}").getAsJsonObject()));
    }

    @Test
    void signatureMustMatch() throws Exception {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("Ed25519");
        KeyPair pair = gen.generateKeyPair();
        KeyPair other = gen.generateKeyPair();
        Path file = root.resolve("a.zip");
        Files.writeString(file, "launcher bytes");
        UpdateKey key = UpdateKey.parse("# FF777 update key\n" + Base64.getEncoder().encodeToString(pair.getPublic().getEncoded()) + "\n");

        Path good = root.resolve("good.sig");
        Files.writeString(good, sign(pair, Files.readAllBytes(file)));
        assertTrue(key.verify(file, good));

        Path forged = root.resolve("forged.sig");
        Files.writeString(forged, sign(other, Files.readAllBytes(file)));
        assertFalse(key.verify(file, forged));

        Files.writeString(file, "tampered bytes");
        assertFalse(key.verify(file, good));

        Path garbage = root.resolve("garbage.sig");
        Files.writeString(garbage, "not base64 !!");
        assertFalse(key.verify(file, garbage));
    }

    private static String sign(KeyPair pair, byte[] data) throws Exception {
        Signature s = Signature.getInstance("Ed25519");
        s.initSign(pair.getPrivate());
        s.update(data);
        return Base64.getEncoder().encodeToString(s.sign());
    }

    @Test
    void picksNewestUnpackedVersion() throws Exception {
        LauncherHome home = new LauncherHome(root);
        for (String v : new String[]{"0.1.0", "0.3.0", "0.2.0", "0.4.0"}) {
            Path dir = root.resolve("app").resolve(v);
            Files.createDirectories(dir.resolve("lib"));
            if (!v.equals("0.4.0")) Files.writeString(dir.resolve(Updater.MARKER), "version=" + v);
        }
        // 0.4.0 has no marker (an unfinished unpack), so 0.3.0 is the newest usable one.
        assertEquals("0.3.0", Updater.installedNewer(home, "0.2.0").getFileName().toString());
        assertNull(Updater.installedNewer(home, "0.3.0"));
        assertNull(Updater.installedNewer(home, "dev"));
        Updater.markFailed(root.resolve("app/0.3.0"));
        assertNull(Updater.installedNewer(home, "0.2.0"));
    }

    @Test
    void installsOnlyCorrectlySignedArchives() throws Exception {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(bytes)) {
            for (String name : new String[]{"ff777-launcher-0.2.0/lib/launcher-app.jar", "ff777-launcher-0.2.0/lib/gson.jar",
                    "ff777-launcher-0.2.0/bin/ff777-launcher", "ff777-launcher-0.2.0/lib/../../../evil.jar"}) {
                zip.putNextEntry(new java.util.zip.ZipEntry(name));
                zip.write(name.getBytes());
                zip.closeEntry();
            }
        }
        byte[] archive = bytes.toByteArray();
        KeyPairGenerator gen = KeyPairGenerator.getInstance("Ed25519");
        KeyPair pair = gen.generateKeyPair();
        UpdateKey key = UpdateKey.parse(Base64.getEncoder().encodeToString(pair.getPublic().getEncoded()));
        java.util.Map<String, byte[]> served = new java.util.HashMap<>();
        served.put("/a.zip", archive);
        served.put("/good.sig", sign(pair, archive).getBytes());
        served.put("/bad.sig", sign(gen.generateKeyPair(), archive).getBytes());
        com.sun.net.httpserver.HttpServer server = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", ex -> {
            byte[] body = served.get(ex.getRequestURI().getPath());
            ex.sendResponseHeaders(body == null ? 404 : 200, body == null ? -1 : body.length);
            if (body != null) ex.getResponseBody().write(body);
            ex.close();
        });
        server.start();
        try {
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            LauncherHome home = new LauncherHome(root);
            Updater updater = new Updater(new dev.ff777.launcher.util.Http("FF777-Launcher/test"), home);

            Updater.Release forged = new Updater.Release("0.2.0", "p", base + "/a.zip", archive.length, base + "/bad.sig");
            assertThrows(java.io.IOException.class, () -> updater.install(forged, key, dev.ff777.launcher.util.ProgressListener.NONE));
            assertFalse(Files.exists(root.resolve("app/0.2.0")));
            assertNull(Updater.installedNewer(home, "0.1.0"));

            // An archive with a path that tries to leave lib/ is refused even when signed.
            Updater.Release good = new Updater.Release("0.2.0", "p", base + "/a.zip", archive.length, base + "/good.sig");
            assertThrows(java.io.IOException.class, () -> updater.install(good, key, dev.ff777.launcher.util.ProgressListener.NONE));
            assertFalse(Files.exists(root.resolve("evil.jar")));
            assertFalse(Files.exists(root.resolve("app/0.2.0")));
            assertFalse(Files.exists(root.resolve("app/0.2.0.part")));

            // A clean, correctly signed archive is unpacked (jars only) and picked up at the next start.
            java.io.ByteArrayOutputStream clean = new java.io.ByteArrayOutputStream();
            try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(clean)) {
                for (String name : new String[]{"ff777-launcher-0.2.0/lib/launcher-app.jar", "ff777-launcher-0.2.0/lib/gson.jar",
                        "ff777-launcher-0.2.0/bin/ff777-launcher"}) {
                    zip.putNextEntry(new java.util.zip.ZipEntry(name));
                    zip.write(1);
                    zip.closeEntry();
                }
            }
            served.put("/clean.zip", clean.toByteArray());
            served.put("/clean.sig", sign(pair, clean.toByteArray()).getBytes());
            Path dir = updater.install(new Updater.Release("0.2.0", "p", base + "/clean.zip", clean.size(), base + "/clean.sig"),
                    key, dev.ff777.launcher.util.ProgressListener.NONE);
            assertTrue(Files.isRegularFile(dir.resolve("lib/launcher-app.jar")));
            assertTrue(Files.isRegularFile(dir.resolve("lib/gson.jar")));
            assertFalse(Files.exists(dir.resolve("bin")));
            assertEquals(dir, Updater.installedNewer(home, "0.1.0"));
        } finally {
            server.stop(0);
        }
    }
}

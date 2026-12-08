package dev.ff777.launcher.update;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.ff777.launcher.LauncherHome;
import dev.ff777.launcher.util.Http;
import dev.ff777.launcher.util.ProgressListener;
import dev.ff777.launcher.util.SafePaths;
import dev.ff777.launcher.version.Json;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Launcher updates from the project's GitHub releases. A new version is downloaded as the release's distribution
 * archive, checked against its Ed25519 signature, and unpacked into {@code <home>/app/<version>/}; the next start
 * of the launcher runs it from there (see {@link #installedNewer}). The running files are never replaced.
 */
public final class Updater {
    public static final String REPOSITORY = "frenchfries777mc/FF777-Launcher";
    static final String LATEST = "https://api.github.com/repos/" + REPOSITORY + "/releases/latest";
    static final String RELEASES_PAGE = "https://github.com/" + REPOSITORY + "/releases";
    private static final String VERSION_PATTERN = "\\d{1,4}(\\.\\d{1,4}){1,3}";
    static final String MARKER = "ff777-update.properties";
    private static final long MAX_ARCHIVE = 256L << 20;

    /** A published release. {@code archiveUrl} and {@code signatureUrl} are null when it has no signed archive. */
    public record Release(String version, String pageUrl, String archiveUrl, long archiveSize, String signatureUrl) {
        public boolean installable() {
            return archiveUrl != null && signatureUrl != null;
        }
    }

    private final Http http;
    private final LauncherHome home;

    public Updater(Http http, LauncherHome home) {
        this.http = http;
        this.home = home;
    }

    /** Compares dotted version numbers; anything unparsable counts as oldest. */
    public static int compare(String a, String b) {
        int[] x = parts(a);
        int[] y = parts(b);
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? x[i] : 0;
            int q = i < y.length ? y[i] : 0;
            if (p != q) return Integer.compare(p, q);
        }
        return 0;
    }

    private static int[] parts(String v) {
        if (v == null || !v.matches(VERSION_PATTERN)) return new int[]{-1};
        String[] s = v.split("\\.");
        int[] out = new int[s.length];
        for (int i = 0; i < s.length; i++) out[i] = Integer.parseInt(s[i]);
        return out;
    }

    /** True for builds that take part in updates (development builds report version "dev"). */
    public static boolean updatable(String currentVersion) {
        return currentVersion != null && currentVersion.matches(VERSION_PATTERN);
    }

    /** Asks GitHub for the latest release; null when the project has published none yet. */
    public Release latest() throws IOException {
        JsonElement parsed;
        try {
            parsed = http.getJson(LATEST);
        } catch (Http.StatusException e) {
            if (e.status == 404) return null;
            throw e;
        }
        if (!parsed.isJsonObject()) throw new IOException("Unexpected answer from GitHub");
        return parseRelease(parsed.getAsJsonObject());
    }

    static Release parseRelease(JsonObject release) throws IOException {
        String tag = Json.string(release, "tag_name");
        String version = tag == null ? null : tag.startsWith("v") ? tag.substring(1) : tag;
        if (version == null || !version.matches(VERSION_PATTERN)) throw new IOException("Release has no version number: " + tag);
        String page = Json.string(release, "html_url");
        if (page == null || !page.startsWith("https://github.com/" + REPOSITORY + "/")) page = RELEASES_PAGE;
        String archive = null;
        String signature = null;
        long size = -1;
        String archiveName = "ff777-launcher-" + version + ".zip";
        if (release.has("assets") && release.get("assets").isJsonArray()) {
            for (JsonElement el : release.getAsJsonArray("assets")) {
                if (!el.isJsonObject()) continue;
                JsonObject asset = el.getAsJsonObject();
                String name = Json.string(asset, "name");
                String url = Json.string(asset, "browser_download_url");
                if (name == null || !fromRepository(url)) continue;
                if (name.equals(archiveName)) {
                    archive = url;
                    size = Json.number(asset, "size", -1);
                } else if (name.equals(archiveName + ".sig")) {
                    signature = url;
                }
            }
        }
        return new Release(version, page, archive, size, signature);
    }

    /** Release files must be this repository's own release downloads. */
    static boolean fromRepository(String url) {
        if (url == null) return false;
        try {
            URI uri = URI.create(url);
            return "https".equals(uri.getScheme()) && "github.com".equals(uri.getHost())
                    && uri.getPath() != null && uri.getPath().startsWith("/" + REPOSITORY + "/releases/download/");
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public Path appDir() {
        return home.root.resolve("app");
    }

    /**
     * Downloads, verifies and unpacks a release. Nothing is unpacked unless the signature matches {@code key}.
     * Returns the folder of the new version.
     */
    public Path install(Release release, UpdateKey key, ProgressListener progress) throws IOException {
        if (key == null) throw new IOException("This build has no update key; download the new version from GitHub");
        if (!release.installable()) throw new IOException("Release " + release.version() + " has no signed archive");
        if (release.archiveSize() > MAX_ARCHIVE) throw new IOException("Update archive is too large");
        Path downloads = home.root.resolve("updates");
        Files.createDirectories(downloads);
        Path archive = downloads.resolve("ff777-launcher-" + release.version() + ".zip");
        Path signature = downloads.resolve(archive.getFileName() + ".sig");
        progress.stage("Downloading FF777 Launcher " + release.version());
        http.download(release.archiveUrl(), archive, null, release.archiveSize());
        http.download(release.signatureUrl(), signature, null, -1);
        progress.stage("Checking signature");
        if (Files.size(signature) > 4096 || !key.verify(archive, signature)) {
            Files.deleteIfExists(archive);
            Files.deleteIfExists(signature);
            throw new IOException("The update's signature does not match; it was not installed");
        }
        progress.stage("Unpacking");
        Path target = appDir().resolve(release.version());
        Path temp = appDir().resolve(release.version() + ".part");
        deleteTree(temp);
        int jars = 0;
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(archive))) {
            ZipEntry e;
            while ((e = in.getNextEntry()) != null) {
                // The archive is Gradle's distribution: ff777-launcher-<version>/lib/*.jar (+ start scripts, not needed).
                String name = e.getName();
                int lib = name.indexOf("/lib/");
                if (e.isDirectory() || lib < 0 || !name.endsWith(".jar")) continue;
                String file = SafePaths.fileName(name.substring(lib + 5));
                Path out = SafePaths.resolveInside(temp.resolve("lib"), file);
                Files.createDirectories(out.getParent());
                Files.copy(in, out);
                jars++;
            }
            if (jars == 0) throw new IOException("Update archive has no launcher files");
        } catch (IOException e) {
            deleteTree(temp);
            throw e;
        }
        Files.writeString(temp.resolve(MARKER), "version=" + release.version() + "\n", StandardCharsets.UTF_8);
        deleteTree(target);
        Files.move(temp, target);
        Files.deleteIfExists(archive);
        Files.deleteIfExists(signature);
        return target;
    }

    /**
     * The newest unpacked version that is newer than {@code currentVersion} and not marked as failed, or null.
     */
    public static Path installedNewer(LauncherHome home, String currentVersion) {
        if (!updatable(currentVersion)) return null;
        Path apps = home.root.resolve("app");
        if (!Files.isDirectory(apps)) return null;
        List<Path> versions = new ArrayList<>();
        try (var dirs = Files.list(apps)) {
            for (Path d : (Iterable<Path>) dirs::iterator) {
                String v = d.getFileName().toString();
                if (v.matches(VERSION_PATTERN) && Files.isRegularFile(d.resolve(MARKER)) && Files.isDirectory(d.resolve("lib"))
                        && !Files.exists(d.resolve("failed"))) {
                    versions.add(d);
                }
            }
        } catch (IOException e) {
            return null;
        }
        versions.sort(Comparator.comparing((Path p) -> p.getFileName().toString(), Updater::compare).reversed());
        if (versions.isEmpty() || compare(versions.get(0).getFileName().toString(), currentVersion) <= 0) return null;
        return versions.get(0);
    }

    /** Marks an unpacked version as broken, so later starts stop handing over to it. */
    public static void markFailed(Path versionDir) {
        try {
            Files.writeString(versionDir.resolve("failed"), "start failed\n", StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            // Nothing better to do; the next start tries again.
        }
    }

    private static void deleteTree(Path dir) throws IOException {
        if (!Files.exists(dir)) return;
        try (var walk = Files.walk(dir)) {
            for (Path p : (Iterable<Path>) walk.sorted(Comparator.reverseOrder())::iterator) Files.deleteIfExists(p);
        }
    }
}

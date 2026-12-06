package dev.ff777.launcher.install;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.ff777.launcher.LauncherHome;
import dev.ff777.launcher.util.Downloader;
import dev.ff777.launcher.util.Hashing.Checksum;
import dev.ff777.launcher.util.OsInfo;
import dev.ff777.launcher.util.ProgressListener;
import dev.ff777.launcher.util.SafePaths;
import dev.ff777.launcher.version.Artifact;
import dev.ff777.launcher.version.Json;
import dev.ff777.launcher.version.Library;
import dev.ff777.launcher.version.ResolvedVersion;
import dev.ff777.launcher.version.VersionManifest;
import dev.ff777.launcher.version.VersionResolver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Downloads everything a version needs: its JSON, client jar, libraries, natives, assets and log config. */
public final class GameInstaller {
    public static final String RESOURCES_URL = "https://resources.download.minecraft.net/";

    private final LauncherHome home;
    private final Downloader downloader;
    private final OsInfo os;

    public GameInstaller(LauncherHome home, Downloader downloader, OsInfo os) {
        this.home = home;
        this.downloader = downloader;
        this.os = os;
    }

    /** Downloads the vanilla version file (checked against the manifest's SHA-1). */
    public void installVersionJson(VersionManifest.Entry entry) throws IOException {
        VersionResolver.checkId(entry.id());
        Path target = home.versions().resolve(entry.id()).resolve(entry.id() + ".json");
        downloader.run(List.of(new Downloader.Task(entry.url(), target, Checksum.sha1(entry.sha1()), -1)), ProgressListener.NONE);
    }

    public void install(ResolvedVersion version, ProgressListener progress) throws IOException {
        VersionResolver resolver = new VersionResolver(home.versions());
        List<Downloader.Task> tasks = new ArrayList<>();

        JsonObject client = version.clientDownload;
        if (client == null) throw new IOException("Version " + version.rootId + " has no client download");
        tasks.add(new Downloader.Task(Json.string(client, "url"), resolver.jarPath(version.rootId),
                Checksum.sha1(Json.string(client, "sha1")), Json.number(client, "size", -1)));

        for (Library library : version.libraries) {
            addArtifact(tasks, library.artifact());
            addArtifact(tasks, library.nativeArtifact(os));
        }

        Path indexFile = null;
        if (version.assetIndex != null) {
            String indexId = Json.string(version.assetIndex, "id");
            indexFile = SafePaths.resolveInside(home.assets().resolve("indexes"), indexId + ".json");
            tasks.add(new Downloader.Task(Json.string(version.assetIndex, "url"), indexFile,
                    Checksum.sha1(Json.string(version.assetIndex, "sha1")), Json.number(version.assetIndex, "size", -1)));
        }

        JsonObject logFile = Json.object(version.logging, "file");
        if (logFile != null) {
            tasks.add(new Downloader.Task(Json.string(logFile, "url"), logConfigPath(version),
                    Checksum.sha1(Json.string(logFile, "sha1")), Json.number(logFile, "size", -1)));
        }

        progress.stage("Downloading game files and libraries");
        downloader.run(tasks, progress);

        progress.stage("Extracting native libraries");
        extractNatives(version, resolver.nativesDir(version.id));

        if (indexFile != null) installAssets(indexFile, progress);
    }

    /** Where the log4j config of this version is stored, or null when it has none. */
    public Path logConfigPath(ResolvedVersion version) throws IOException {
        JsonObject logFile = Json.object(version.logging, "file");
        if (logFile == null) return null;
        return SafePaths.resolveInside(home.assets().resolve("log_configs"), Json.string(logFile, "id"));
    }

    private void addArtifact(List<Downloader.Task> tasks, Artifact artifact) throws IOException {
        if (artifact == null) return;
        Path target = SafePaths.resolveInside(home.libraries(), artifact.path());
        tasks.add(new Downloader.Task(artifact.url(), target, Checksum.sha1(artifact.sha1()), artifact.size()));
    }

    private void extractNatives(ResolvedVersion version, Path nativesDir) throws IOException {
        deleteTree(nativesDir);
        Files.createDirectories(nativesDir);
        for (Library library : version.libraries) {
            Artifact artifact = library.nativeArtifact(os);
            if (artifact == null) continue;
            Path jar = SafePaths.resolveInside(home.libraries(), artifact.path());
            List<String> excludes = library.extractExcludes();
            try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(jar))) {
                ZipEntry entry;
                while ((entry = zip.getNextEntry()) != null) {
                    String name = entry.getName();
                    if (entry.isDirectory() || excluded(name, excludes)) continue;
                    Path target = SafePaths.resolveInside(nativesDir, name);
                    Files.createDirectories(target.getParent());
                    Files.copy(zip, target, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    private static boolean excluded(String name, List<String> excludes) {
        for (String prefix : excludes) {
            if (name.startsWith(prefix)) return true;
        }
        return false;
    }

    private void installAssets(Path indexFile, ProgressListener progress) throws IOException {
        JsonObject index = Json.read(indexFile);
        JsonObject objects = Json.object(index, "objects");
        if (objects == null) return;
        Path objectsDir = home.assets().resolve("objects");
        List<Downloader.Task> tasks = new ArrayList<>();
        for (Map.Entry<String, JsonElement> entry : objects.entrySet()) {
            if (!entry.getValue().isJsonObject()) continue;
            String hash = Json.string(entry.getValue().getAsJsonObject(), "hash");
            if (hash == null || !hash.matches("[0-9a-fA-F]{40}")) throw new IOException("Bad asset hash for " + entry.getKey());
            String rel = hash.substring(0, 2) + "/" + hash;
            tasks.add(new Downloader.Task(RESOURCES_URL + rel, objectsDir.resolve(rel), Checksum.sha1(hash),
                    Json.number(entry.getValue().getAsJsonObject(), "size", -1)));
        }
        progress.stage("Downloading assets (" + tasks.size() + " files)");
        downloader.run(tasks, progress);

        // 1.6 - 1.7.2 ("legacy" index) read assets from a folder that mirrors their original names.
        if (Json.bool(index, "virtual")) {
            String indexId = indexFile.getFileName().toString().replaceFirst("\\.json$", "");
            Path virtualDir = home.assets().resolve("virtual").resolve(indexId);
            copyAssets(objects, objectsDir, virtualDir);
        }
    }

    /**
     * Copies assets under their original names. Used for the virtual folder and, for pre-1.6 versions
     * ({@code map_to_resources}), for the instance's {@code resources} folder at launch.
     */
    public static void copyAssets(JsonObject objects, Path objectsDir, Path targetDir) throws IOException {
        for (Map.Entry<String, JsonElement> entry : objects.entrySet()) {
            if (!entry.getValue().isJsonObject()) continue;
            String hash = Json.string(entry.getValue().getAsJsonObject(), "hash");
            if (hash == null || hash.length() < 2) continue;
            Path source = objectsDir.resolve(hash.substring(0, 2)).resolve(hash);
            Path target = SafePaths.resolveInside(targetDir, entry.getKey());
            long size = Json.number(entry.getValue().getAsJsonObject(), "size", -1);
            if (Files.isRegularFile(target) && (size < 0 || Files.size(target) == size)) continue;
            Files.createDirectories(target.getParent());
            Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    static void deleteTree(Path dir) throws IOException {
        if (!Files.exists(dir)) return;
        try (Stream<Path> walk = Files.walk(dir)) {
            for (Path p : (Iterable<Path>) walk.sorted(Comparator.reverseOrder())::iterator) {
                Files.deleteIfExists(p);
            }
        }
    }

    /** Reads a file of an installed asset index; used by the launch step for pre-1.6 resource copying. */
    public JsonObject readAssetIndex(String indexId) throws IOException {
        Path file = SafePaths.resolveInside(home.assets().resolve("indexes"), indexId + ".json");
        return Json.read(file);
    }
}

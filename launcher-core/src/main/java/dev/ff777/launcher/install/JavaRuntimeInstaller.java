package dev.ff777.launcher.install;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.ff777.launcher.LauncherHome;
import dev.ff777.launcher.util.Downloader;
import dev.ff777.launcher.util.Hashing.Checksum;
import dev.ff777.launcher.util.Http;
import dev.ff777.launcher.util.OsInfo;
import dev.ff777.launcher.util.ProgressListener;
import dev.ff777.launcher.util.SafePaths;
import dev.ff777.launcher.version.Json;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.PosixFilePermission;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Installs the Java runtime a version asks for ({@code javaVersion.component}) from Mojang's runtime manifest,
 * so players never have to install Java themselves.
 */
public final class JavaRuntimeInstaller {
    public static final String ALL_URL =
            "https://launchermeta.mojang.com/v1/products/java-runtime/2ec0cc96c44e5a76b9c8b7c39df7210883d12871/all.json";
    private static final String MARKER = ".ff777-runtime";

    /** Thrown when Mojang publishes no runtime for this machine (e.g. Linux on ARM); the user must pick a Java. */
    public static final class UnsupportedPlatformException extends IOException {
        public UnsupportedPlatformException(String message) {
            super(message);
        }
    }

    private final LauncherHome home;
    private final Http http;
    private final Downloader downloader;
    private final OsInfo os;

    public JavaRuntimeInstaller(LauncherHome home, Http http, Downloader downloader, OsInfo os) {
        this.home = home;
        this.http = http;
        this.downloader = downloader;
        this.os = os;
    }

    /** Makes sure the runtime is installed and returns its {@code java} executable. */
    public Path ensure(String component, ProgressListener progress) throws IOException {
        if (!component.matches("[a-z0-9-]+")) throw new IOException("Bad runtime name: " + component);
        String platform = os.runtimePlatform();
        if (platform == null) {
            throw new UnsupportedPlatformException("Mojang provides no Java runtime for " + os + "; choose a Java installation manually");
        }
        Path dir = home.runtimes().resolve(component).resolve(platform);

        JsonObject all;
        try {
            all = http.getJson(ALL_URL).getAsJsonObject();
        } catch (IOException e) {
            // Offline: an installed runtime is still usable.
            Path java = javaExecutable(dir);
            if (Files.isRegularFile(dir.resolve(MARKER)) && Files.isRegularFile(java)) return java;
            throw e;
        }
        JsonArray entries = Json.array(Json.object(all, platform), component);
        if (entries == null || entries.size() == 0) {
            throw new UnsupportedPlatformException("Mojang provides no " + component + " for " + platform);
        }
        JsonObject entry = entries.get(0).getAsJsonObject();
        JsonObject manifestRef = Json.object(entry, "manifest");
        String versionName = Json.string(Json.object(entry, "version"), "name");
        String manifestSha1 = Json.string(manifestRef, "sha1");
        String markerText = versionName + "\n" + manifestSha1 + "\n";

        Path marker = dir.resolve(MARKER);
        Path java = javaExecutable(dir);
        if (Files.isRegularFile(marker) && Files.isRegularFile(java)
                && markerText.equals(Files.readString(marker, StandardCharsets.UTF_8))) {
            return java;
        }

        progress.stage("Installing Java " + versionName + " (" + component + ")");
        Path manifestFile = home.cache().resolve("runtime-" + component + "-" + platform + ".json");
        downloader.run(List.of(new Downloader.Task(Json.string(manifestRef, "url"), manifestFile,
                Checksum.sha1(manifestSha1), Json.number(manifestRef, "size", -1))), ProgressListener.NONE);
        JsonObject files = Json.object(Json.read(manifestFile), "files");
        if (files == null) throw new IOException("Runtime manifest without files");

        Files.deleteIfExists(marker);
        List<Downloader.Task> tasks = new ArrayList<>();
        List<Path> executables = new ArrayList<>();
        List<Map.Entry<Path, String>> links = new ArrayList<>();
        for (Map.Entry<String, JsonElement> e : files.entrySet()) {
            JsonObject file = e.getValue().getAsJsonObject();
            Path target = SafePaths.resolveInside(dir, e.getKey());
            String type = Json.string(file, "type");
            if ("directory".equals(type)) {
                Files.createDirectories(target);
            } else if ("file".equals(type)) {
                JsonObject raw = Json.object(Json.object(file, "downloads"), "raw");
                if (raw == null) throw new IOException("Runtime file without download: " + e.getKey());
                tasks.add(new Downloader.Task(Json.string(raw, "url"), target, Checksum.sha1(Json.string(raw, "sha1")),
                        Json.number(raw, "size", -1)));
                if (Json.bool(file, "executable")) executables.add(target);
            } else if ("link".equals(type)) {
                links.add(Map.entry(target, Json.string(file, "target")));
            }
        }
        downloader.run(tasks, progress);

        for (Path executable : executables) makeExecutable(executable);
        for (Map.Entry<Path, String> link : links) createLink(dir, link.getKey(), link.getValue());

        if (!Files.isRegularFile(java)) throw new IOException("Runtime installed but no java found at " + java);
        Files.writeString(marker, markerText, StandardCharsets.UTF_8);
        return java;
    }

    public Path javaExecutable(Path runtimeDir) {
        switch (os.family) {
            case WINDOWS:
                return runtimeDir.resolve("bin").resolve("java.exe");
            case OSX:
                return runtimeDir.resolve("jre.bundle").resolve("Contents").resolve("Home").resolve("bin").resolve("java");
            default:
                return runtimeDir.resolve("bin").resolve("java");
        }
    }

    private static void makeExecutable(Path file) throws IOException {
        try {
            Set<PosixFilePermission> perms = EnumSet.copyOf(Files.getPosixFilePermissions(file));
            perms.add(PosixFilePermission.OWNER_EXECUTE);
            perms.add(PosixFilePermission.GROUP_EXECUTE);
            perms.add(PosixFilePermission.OTHERS_EXECUTE);
            Files.setPosixFilePermissions(file, perms);
        } catch (UnsupportedOperationException e) {
            // Windows: no POSIX permissions, nothing to do.
        }
    }

    private static void createLink(Path runtimeDir, Path link, String target) throws IOException {
        if (target == null || target.isEmpty()) return;
        // The link target must stay inside the runtime folder.
        Path resolved = link.getParent().resolve(target).normalize();
        if (!resolved.startsWith(runtimeDir.toAbsolutePath().normalize())) {
            throw new IOException("Refusing runtime link outside the runtime: " + link + " -> " + target);
        }
        Files.createDirectories(link.getParent());
        Files.deleteIfExists(link);
        try {
            Files.createSymbolicLink(link, Paths.get(target));
        } catch (UnsupportedOperationException | FileSystemException e) {
            // Windows without symlink rights: copy the file instead.
            if (Files.isRegularFile(resolved)) Files.copy(resolved, link);
        }
    }
}

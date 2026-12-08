package dev.ff777.launcher.mods;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import dev.ff777.launcher.instance.Instance;
import dev.ff777.launcher.util.Downloader;
import dev.ff777.launcher.util.GameVersions;
import dev.ff777.launcher.util.Hashing;
import dev.ff777.launcher.util.ProgressListener;
import dev.ff777.launcher.util.SafePaths;
import dev.ff777.launcher.version.Json;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Modrinth modpacks ({@code .mrpack}, format 1). Exported packs link Modrinth files by their official download
 * address and hash instead of copying them; only files that are not on Modrinth and the {@code config} folder go into
 * the pack. Imported packs are checked before anything is written: paths must stay inside the game folder, downloads
 * must come from the hosts the format allows, and every download is checked against its hash.
 */
public final class Mrpack {
    public static final String INDEX = "modrinth.index.json";
    /** Download hosts allowed by the .mrpack format. */
    static final Set<String> DOWNLOAD_HOSTS = Set.of("cdn.modrinth.com", "github.com", "raw.githubusercontent.com", "gitlab.com");
    /** Folders a pack may put files into. */
    private static final Set<String> FOLDERS = Set.of("mods", "shaderpacks", "resourcepacks", "config", "defaultconfigs",
            "kubejs", "scripts", "datapacks");
    private static final long MAX_FILE = 1L << 30;
    private static final long MAX_OVERRIDES = 2L << 30;
    private static final int MAX_ENTRIES = 20000;

    /** One file to download. */
    public record PackFile(String path, String url, String sha1, String sha512, long size) {
    }

    /** What a pack asks for, read from its index. */
    public record Pack(String name, String summary, String gameVersion, String loader, String loaderVersion,
                       List<PackFile> files, int overrides) {
    }

    /** What an export wrote: files linked from Modrinth, files copied into the pack, and files left out. */
    public record ExportResult(int linked, int embedded, List<String> skipped) {
    }

    private Mrpack() {
    }

    // ---- export ------------------------------------------------------------------------------------------------

    /**
     * Writes {@code instance} as a pack. {@code ff777-client} is left out: the launcher installs its own build of it
     * into every supported instance, so the pack never carries a copy.
     *
     * @param includeOptions also put {@code options.txt} (keys, video settings) into the pack
     */
    public static ExportResult export(Instance instance, Path gameDir, ModrinthClient modrinth, Path out, boolean includeOptions,
                                      ProgressListener progress) throws IOException {
        progress.stage("Reading files");
        Map<String, Path> candidates = new LinkedHashMap<>();
        List<String> skipped = new ArrayList<>();
        for (ContentType type : ContentType.values()) {
            Path dir = gameDir.resolve(type.folder);
            if (!Files.isDirectory(dir)) continue;
            try (var files = Files.list(dir)) {
                for (Path f : (Iterable<Path>) files::iterator) {
                    String name = f.getFileName().toString();
                    if (!Files.isRegularFile(f) || !type.accepts(name)) continue;
                    if (name.toLowerCase(Locale.ROOT).startsWith("ff777-client")) {
                        skipped.add(type.folder + "/" + name);
                        continue;
                    }
                    candidates.put(type.folder + "/" + name, f);
                }
            }
        }
        Map<Path, String> sha512 = new HashMap<>();
        for (Path f : candidates.values()) sha512.put(f, Hashing.hex(f, "SHA-512"));

        progress.stage("Looking up files on Modrinth");
        Map<String, ModrinthClient.ModVersion> known = sha512.isEmpty() ? Map.of()
                : modrinth.versionsByHash(new ArrayList<>(sha512.values()));

        JsonArray files = new JsonArray();
        List<String> embed = new ArrayList<>();
        for (Map.Entry<String, Path> e : candidates.entrySet()) {
            String hash = sha512.get(e.getValue());
            ModrinthClient.ModVersion v = known.get(hash);
            if (v == null || v.url() == null || !allowedUrl(v.url())) {
                embed.add(e.getKey());
                continue;
            }
            JsonObject file = new JsonObject();
            file.addProperty("path", e.getKey());
            JsonObject hashes = new JsonObject();
            hashes.addProperty("sha1", Hashing.hex(e.getValue(), "SHA-1"));
            hashes.addProperty("sha512", hash);
            file.add("hashes", hashes);
            JsonObject env = new JsonObject();
            env.addProperty("client", "required");
            env.addProperty("server", "unsupported");
            file.add("env", env);
            JsonArray downloads = new JsonArray();
            downloads.add(v.url());
            file.add("downloads", downloads);
            file.addProperty("fileSize", Files.size(e.getValue()));
            files.add(file);
        }

        JsonObject index = new JsonObject();
        index.addProperty("formatVersion", 1);
        index.addProperty("game", "minecraft");
        index.addProperty("versionId", "1.0.0");
        index.addProperty("name", instance.name);
        index.addProperty("summary", "Exported from FF777 Launcher");
        index.add("files", files);
        JsonObject deps = new JsonObject();
        deps.addProperty("minecraft", instance.gameVersion);
        // Legacy Fabric has no key of its own in the format; FF777 reads fabric-loader on versions before 1.14 as Legacy Fabric.
        if (!"none".equals(instance.loader) && instance.loaderVersion != null) deps.addProperty("fabric-loader", instance.loaderVersion);
        index.add("dependencies", deps);

        progress.stage("Writing pack");
        Files.createDirectories(out.toAbsolutePath().getParent());
        Path temp = out.resolveSibling(out.getFileName() + ".part");
        int embedded = 0;
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(temp))) {
            zip.putNextEntry(new ZipEntry(INDEX));
            zip.write(Json.GSON.toJson(index).getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            for (String path : embed) {
                addFile(zip, "overrides/" + path, candidates.get(path));
                embedded++;
            }
            Path config = gameDir.resolve("config");
            if (Files.isDirectory(config)) embedded += addTree(zip, config, "overrides/config/");
            if (includeOptions && Files.isRegularFile(gameDir.resolve("options.txt"))) {
                addFile(zip, "overrides/options.txt", gameDir.resolve("options.txt"));
                embedded++;
            }
        } catch (IOException e) {
            Files.deleteIfExists(temp);
            throw e;
        }
        Files.move(temp, out, StandardCopyOption.REPLACE_EXISTING);
        return new ExportResult(files.size(), embedded, skipped);
    }

    private static void addFile(ZipOutputStream zip, String name, Path file) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        Files.copy(file, zip);
        zip.closeEntry();
    }

    private static int addTree(ZipOutputStream zip, Path dir, String prefix) throws IOException {
        int[] count = {0};
        Files.walkFileTree(dir, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                addFile(zip, prefix + dir.relativize(file).toString().replace('\\', '/'), file);
                count[0]++;
                return FileVisitResult.CONTINUE;
            }
        });
        return count[0];
    }

    // ---- import ------------------------------------------------------------------------------------------------

    static boolean allowedUrl(String url) {
        try {
            URI uri = URI.create(url);
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            return "https".equals(uri.getScheme()) && DOWNLOAD_HOSTS.contains(host) && uri.getUserInfo() == null;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** Checks a relative path from a pack: inside the game folder, in a folder packs may use, no hidden tricks. */
    static String checkPath(String path) throws IOException {
        if (path == null) throw new IOException("File without a path");
        String p = path.replace('\\', '/');
        SafePaths.resolveInside(Path.of("/check"), p);
        String top = p.contains("/") ? p.substring(0, p.indexOf('/')) : "";
        if (!FOLDERS.contains(top) && !p.equals("options.txt")) throw new IOException("Pack writes outside the allowed folders: " + path);
        for (String part : p.split("/")) {
            if (part.isEmpty() || part.equals(".") || part.equals("..")) throw new IOException("Bad path in pack: " + path);
        }
        return p;
    }

    /** Reads and checks the pack's index without writing anything. */
    public static Pack read(Path packFile) throws IOException {
        try (ZipFile zip = new ZipFile(packFile.toFile())) {
            ZipEntry entry = zip.getEntry(INDEX);
            if (entry == null) throw new IOException("Not a Modrinth pack (no " + INDEX + ")");
            if (entry.getSize() > 16L << 20) throw new IOException("Pack index is too large");
            JsonObject index;
            try (InputStream in = zip.getInputStream(entry)) {
                JsonElement parsed = Json.parse(new String(in.readNBytes(16 << 20), StandardCharsets.UTF_8));
                if (!parsed.isJsonObject()) throw new IOException("Broken pack index");
                index = parsed.getAsJsonObject();
            } catch (JsonParseException e) {
                throw new IOException("Broken pack index: " + e.getMessage(), e);
            }
            if (Json.number(index, "formatVersion", -1) != 1) throw new IOException("Unsupported pack format");
            if (!"minecraft".equals(Json.string(index, "game"))) throw new IOException("Not a Minecraft pack");
            JsonObject deps = Json.object(index, "dependencies");
            String game = deps == null ? null : Json.string(deps, "minecraft");
            if (game == null || !game.matches("[A-Za-z0-9._\\- ]{1,32}")) throw new IOException("Pack names no Minecraft version");
            String loader = "none";
            String loaderVersion = null;
            for (String key : deps.keySet()) {
                switch (key) {
                    case "minecraft" -> {
                    }
                    case "fabric-loader" -> {
                        loaderVersion = Json.string(deps, key);
                        loader = GameVersions.atLeast(game, "1.14") ? "fabric" : "legacy-fabric";
                    }
                    default -> throw new IOException("This pack needs " + key + ", which FF777 Launcher does not install");
                }
            }
            if (loaderVersion != null && !loaderVersion.matches("[A-Za-z0-9._+\\-]{1,64}")) throw new IOException("Bad loader version");

            List<PackFile> files = new ArrayList<>();
            JsonArray list = index.has("files") && index.get("files").isJsonArray() ? index.getAsJsonArray("files") : new JsonArray();
            if (list.size() > MAX_ENTRIES) throw new IOException("Pack lists too many files");
            for (JsonElement el : list) {
                if (!el.isJsonObject()) throw new IOException("Broken file entry");
                JsonObject f = el.getAsJsonObject();
                JsonObject env = Json.object(f, "env");
                if (env != null && "unsupported".equals(Json.string(env, "client"))) continue;
                String path = checkPath(Json.string(f, "path"));
                JsonObject hashes = Json.object(f, "hashes");
                String sha1 = hashes == null ? null : Json.string(hashes, "sha1");
                String sha512 = hashes == null ? null : Json.string(hashes, "sha512");
                if ((sha512 == null || !sha512.matches("[0-9a-fA-F]{128}")) && (sha1 == null || !sha1.matches("[0-9a-fA-F]{40}"))) {
                    throw new IOException("File without a hash: " + path);
                }
                long size = Json.number(f, "fileSize", -1);
                if (size > MAX_FILE) throw new IOException("File is too large: " + path);
                String url = null;
                if (f.has("downloads") && f.get("downloads").isJsonArray()) {
                    for (JsonElement d : f.getAsJsonArray("downloads")) {
                        if (d.isJsonPrimitive() && allowedUrl(d.getAsString())) {
                            url = d.getAsString();
                            break;
                        }
                    }
                }
                if (url == null) throw new IOException("No allowed download address for " + path);
                files.add(new PackFile(path, url, sha1, sha512, size));
            }
            int overrides = 0;
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry e = entries.nextElement();
                String overridePath = overridePath(e.getName());
                if (overridePath == null || e.isDirectory()) continue;
                checkPath(overridePath);
                if (++overrides > MAX_ENTRIES) throw new IOException("Pack has too many files");
            }
            String name = Json.string(index, "name");
            String summary = Json.string(index, "summary");
            return new Pack(name == null ? "modpack" : name, summary, game, loader, loaderVersion, files, overrides);
        } catch (java.util.zip.ZipException e) {
            throw new IOException("Not a valid pack file: " + e.getMessage(), e);
        }
    }

    /** The path inside the game folder for an override entry, or null for other entries. */
    static String overridePath(String entry) {
        for (String prefix : new String[]{"overrides/", "client-overrides/"}) {
            if (entry.startsWith(prefix) && entry.length() > prefix.length()) return entry.substring(prefix.length());
        }
        return null;
    }

    /**
     * Downloads the pack's files and unpacks its overrides into {@code gameDir} ({@code client-overrides} after
     * {@code overrides}, as the format says). Returns the paths written, relative to the game folder.
     */
    public static List<String> apply(Pack pack, Path packFile, Path gameDir, Downloader downloader, ProgressListener progress)
            throws IOException {
        List<String> written = new ArrayList<>();
        List<Downloader.Task> tasks = new ArrayList<>();
        for (PackFile f : pack.files()) {
            Hashing.Checksum checksum = f.sha512() != null && f.sha512().matches("[0-9a-fA-F]{128}")
                    ? Hashing.Checksum.sha512(f.sha512().toLowerCase(Locale.ROOT))
                    : Hashing.Checksum.sha1(f.sha1().toLowerCase(Locale.ROOT));
            tasks.add(new Downloader.Task(f.url(), SafePaths.resolveInside(gameDir, f.path()), checksum, f.size()));
            written.add(f.path());
        }
        if (!tasks.isEmpty()) {
            progress.stage("Downloading pack files");
            downloader.run(tasks, progress);
        }
        progress.stage("Unpacking pack settings");
        long total = 0;
        byte[] buffer = new byte[65536];
        try (ZipFile zip = new ZipFile(packFile.toFile())) {
            for (String prefix : new String[]{"overrides/", "client-overrides/"}) {
                var entries = zip.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry e = entries.nextElement();
                    if (e.isDirectory() || !e.getName().startsWith(prefix) || e.getName().length() == prefix.length()) continue;
                    String path = checkPath(e.getName().substring(prefix.length()));
                    Path out = SafePaths.resolveInside(gameDir, path);
                    Files.createDirectories(out.getParent());
                    try (InputStream in = zip.getInputStream(e); OutputStream os = Files.newOutputStream(out)) {
                        int n;
                        while ((n = in.read(buffer)) > 0) {
                            total += n;
                            if (total > MAX_OVERRIDES) throw new IOException("Pack settings are too large");
                            os.write(buffer, 0, n);
                        }
                    }
                    written.add(path);
                }
            }
        }
        return written;
    }
}

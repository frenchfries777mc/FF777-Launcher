package dev.ff777.launcher.version;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.ff777.launcher.util.Http;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/** Mojang's list of every Minecraft: Java Edition version. Cached on disk so the launcher works offline. */
public final class VersionManifest {
    public static final String URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";

    public record Entry(String id, String type, String url, String sha1, String releaseTime) {
    }

    public final String latestRelease;
    public final String latestSnapshot;
    public final List<Entry> versions;

    private VersionManifest(String latestRelease, String latestSnapshot, List<Entry> versions) {
        this.latestRelease = latestRelease;
        this.latestSnapshot = latestSnapshot;
        this.versions = List.copyOf(versions);
    }

    /** Fetches the manifest; on network failure falls back to the cached copy if there is one. */
    public static VersionManifest load(Http http, Path cacheFile) throws IOException {
        try {
            String text = http.getString(URL);
            VersionManifest manifest = parse(text);
            Files.createDirectories(cacheFile.getParent());
            Path temp = cacheFile.resolveSibling(cacheFile.getFileName() + ".tmp");
            Files.writeString(temp, text, StandardCharsets.UTF_8);
            Files.move(temp, cacheFile, StandardCopyOption.REPLACE_EXISTING);
            return manifest;
        } catch (IOException e) {
            if (Files.isRegularFile(cacheFile)) return parse(Files.readString(cacheFile, StandardCharsets.UTF_8));
            throw e;
        }
    }

    static VersionManifest parse(String text) throws IOException {
        JsonElement root = Json.parse(text);
        if (!root.isJsonObject()) throw new IOException("Bad version manifest");
        JsonObject obj = root.getAsJsonObject();
        JsonObject latest = Json.object(obj, "latest");
        List<Entry> entries = new ArrayList<>();
        var array = Json.array(obj, "versions");
        if (array != null) {
            for (JsonElement e : array) {
                if (!e.isJsonObject()) continue;
                JsonObject v = e.getAsJsonObject();
                entries.add(new Entry(Json.string(v, "id"), Json.string(v, "type"), Json.string(v, "url"),
                        Json.string(v, "sha1"), Json.string(v, "releaseTime")));
            }
        }
        return new VersionManifest(Json.string(latest, "release"), Json.string(latest, "snapshot"), entries);
    }

    public Entry find(String id) {
        for (Entry entry : versions) {
            if (entry.id().equals(id)) return entry;
        }
        return null;
    }
}

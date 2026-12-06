package dev.ff777.launcher.mods;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.ff777.launcher.util.Http;
import dev.ff777.launcher.version.Json;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** The parts of the Modrinth API v2 the launcher needs. */
public final class ModrinthClient {
    public static final String API = "https://api.modrinth.com/v2";

    public record Dependency(String projectId, String versionId, String type) {
    }

    public record ModVersion(String projectId, String versionId, String versionNumber, String versionType,
                             String fileName, String url, String sha512, String sha1, long size,
                             List<Dependency> dependencies) {
    }

    private final Http http;

    public ModrinthClient(Http http) {
        this.http = http;
    }

    /** Best version of a project for this game version and loader, or null when there is none. */
    public ModVersion best(String projectIdOrSlug, String gameVersion, String loader) throws IOException {
        if (!projectIdOrSlug.matches("[A-Za-z0-9_.-]+")) throw new IOException("Bad project: " + projectIdOrSlug);
        String url = API + "/project/" + projectIdOrSlug + "/version"
                + "?loaders=" + encode("[\"" + loader + "\"]")
                + "&game_versions=" + encode("[\"" + gameVersion + "\"]");
        JsonElement list;
        try {
            list = http.getJson(url);
        } catch (Http.StatusException e) {
            if (e.status == 404) return null;
            throw e;
        }
        if (!list.isJsonArray()) throw new IOException("Unexpected Modrinth answer for " + projectIdOrSlug);
        return pick(list.getAsJsonArray());
    }

    public ModVersion version(String versionId) throws IOException {
        if (!versionId.matches("[A-Za-z0-9]+")) throw new IOException("Bad version id: " + versionId);
        JsonElement json = http.getJson(API + "/version/" + versionId);
        return parse(json.getAsJsonObject());
    }

    /**
     * Modrinth lists newest first. Prefer the newest release; when a project has no release for this game version
     * (common right after a Minecraft update, e.g. Sodium for 26.3), take the newest beta, then the newest alpha.
     */
    static ModVersion pick(JsonArray versions) {
        for (String wanted : new String[]{"release", "beta", "alpha"}) {
            for (JsonElement element : versions) {
                if (!element.isJsonObject()) continue;
                JsonObject v = element.getAsJsonObject();
                if (wanted.equals(Json.string(v, "version_type"))) {
                    ModVersion parsed = parse(v);
                    if (parsed != null) return parsed;
                }
            }
        }
        return null;
    }

    static ModVersion parse(JsonObject v) {
        JsonArray files = Json.array(v, "files");
        if (files == null || files.size() == 0) return null;
        JsonObject file = null;
        for (JsonElement f : files) {
            if (Json.bool(f.getAsJsonObject(), "primary")) {
                file = f.getAsJsonObject();
                break;
            }
        }
        if (file == null) file = files.get(0).getAsJsonObject();
        JsonObject hashes = Json.object(file, "hashes");

        List<Dependency> deps = new ArrayList<>();
        JsonArray depArray = Json.array(v, "dependencies");
        if (depArray != null) {
            for (JsonElement d : depArray) {
                JsonObject dep = d.getAsJsonObject();
                deps.add(new Dependency(Json.string(dep, "project_id"), Json.string(dep, "version_id"),
                        Json.string(dep, "dependency_type")));
            }
        }
        return new ModVersion(Json.string(v, "project_id"), Json.string(v, "id"), Json.string(v, "version_number"),
                Json.string(v, "version_type"), Json.string(file, "filename"), Json.string(file, "url"),
                Json.string(hashes, "sha512"), Json.string(hashes, "sha1"), Json.number(file, "size", -1), deps);
    }

    private static String encode(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}

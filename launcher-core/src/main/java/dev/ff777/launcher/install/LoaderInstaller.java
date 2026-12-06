package dev.ff777.launcher.install;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.ff777.launcher.LauncherHome;
import dev.ff777.launcher.util.Http;
import dev.ff777.launcher.version.Json;
import dev.ff777.launcher.version.VersionResolver;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Installs Fabric or Legacy Fabric by saving the loader's launcher profile as a version that inherits vanilla. */
public final class LoaderInstaller {
    private final LauncherHome home;
    private final Http http;

    public LoaderInstaller(LauncherHome home, Http http) {
        this.home = home;
        this.http = http;
    }

    /**
     * Newest stable loader version for this game version, or the newest at all when none is marked stable.
     * Returns null when the loader does not support the game version.
     */
    public String latestLoader(LoaderType type, String gameVersion) throws IOException {
        if (type.meta == null) return null;
        JsonElement list;
        try {
            list = http.getJson(type.meta + "/versions/loader/" + encode(gameVersion));
        } catch (Http.StatusException e) {
            return null;
        }
        if (!list.isJsonArray() || list.getAsJsonArray().size() == 0) return null;
        String first = null;
        for (JsonElement element : list.getAsJsonArray()) {
            JsonObject loader = Json.object(element.getAsJsonObject(), "loader");
            String version = Json.string(loader, "version");
            if (version == null) continue;
            if (first == null) first = version;
            if (Json.bool(loader, "stable")) return version;
        }
        return first;
    }

    /** Picks Fabric when it supports the version, else Legacy Fabric, else none. */
    public LoaderType pickAutomatically(String gameVersion) throws IOException {
        if (latestLoader(LoaderType.FABRIC, gameVersion) != null) return LoaderType.FABRIC;
        if (latestLoader(LoaderType.LEGACY_FABRIC, gameVersion) != null) return LoaderType.LEGACY_FABRIC;
        return LoaderType.NONE;
    }

    /** Saves the loader profile and returns its version id (e.g. {@code fabric-loader-0.20.1-26.3}). */
    public String install(LoaderType type, String gameVersion, String loaderVersion) throws IOException {
        if (type.meta == null) throw new IllegalArgumentException("No loader to install");
        String url = type.meta + "/versions/loader/" + encode(gameVersion) + "/" + encode(loaderVersion) + "/profile/json";
        String text = http.getString(url);
        JsonElement parsed = Json.parse(text);
        if (!parsed.isJsonObject()) throw new IOException("Bad loader profile from " + url);
        JsonObject profile = parsed.getAsJsonObject();
        String id = Json.string(profile, "id");
        VersionResolver.checkId(id);
        if (!gameVersion.equals(Json.string(profile, "inheritsFrom"))) {
            throw new IOException("Loader profile " + id + " does not inherit from " + gameVersion);
        }
        Path target = home.versions().resolve(id).resolve(id + ".json");
        Files.createDirectories(target.getParent());
        Path temp = target.resolveSibling(id + ".json.tmp");
        Files.writeString(temp, Json.GSON.toJson(profile), StandardCharsets.UTF_8);
        Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        return id;
    }

    private static String encode(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
    }
}

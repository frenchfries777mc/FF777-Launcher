package dev.ff777.launcher.version;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Reads version files from {@code versions/<id>/<id>.json} and merges their {@code inheritsFrom} chain. */
public final class VersionResolver {
    private static final int MAX_DEPTH = 8;

    private final Path versionsDir;

    public VersionResolver(Path versionsDir) {
        this.versionsDir = versionsDir;
    }

    public Path jsonPath(String id) {
        checkId(id);
        return versionsDir.resolve(id).resolve(id + ".json");
    }

    public Path jarPath(String id) {
        checkId(id);
        return versionsDir.resolve(id).resolve(id + ".jar");
    }

    public Path nativesDir(String id) {
        checkId(id);
        return versionsDir.resolve(id).resolve("natives");
    }

    public static void checkId(String id) {
        if (id == null || id.isEmpty() || id.contains("/") || id.contains("\\") || id.equals(".") || id.equals("..")
                || id.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("Bad version id: " + id);
        }
    }

    public ResolvedVersion resolve(String id, RuleContext ctx) throws IOException {
        // child first: [fabric-loader-x-26.3, 26.3]
        List<JsonObject> chain = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        String current = id;
        while (current != null) {
            if (!seen.add(current) || chain.size() >= MAX_DEPTH) {
                throw new IOException("Version inheritance loop or too deep at " + current);
            }
            Path file = jsonPath(current);
            if (!Files.isRegularFile(file)) throw new IOException("Version " + current + " is not installed (" + file + ")");
            JsonObject json = Json.read(file);
            chain.add(json);
            current = Json.string(json, "inheritsFrom");
        }
        return merge(id, chain, ctx);
    }

    /** Merges a chain given child first. Package-private for tests. */
    static ResolvedVersion merge(String id, List<JsonObject> chain, RuleContext ctx) {
        JsonObject root = chain.get(chain.size() - 1);
        String rootId = Json.string(root, "id");
        if (rootId == null) rootId = id;

        String type = firstString(chain, "type");
        String mainClass = firstString(chain, "mainClass");
        if (mainClass == null) throw new IllegalArgumentException("Version " + id + " has no mainClass");
        String legacyArgs = firstString(chain, "minecraftArguments");
        String assets = firstString(chain, "assets");
        JsonObject assetIndex = firstObject(chain, "assetIndex");
        JsonObject javaVersion = firstObject(chain, "javaVersion");
        JsonObject logging = null;
        for (JsonObject json : chain) {
            JsonObject client = Json.object(Json.object(json, "logging"), "client");
            if (client != null) {
                logging = client;
                break;
            }
        }
        JsonObject clientDownload = Json.object(Json.object(root, "downloads"), "client");
        if (assets == null && assetIndex != null) assets = Json.string(assetIndex, "id");

        // Libraries: child entries win over parent entries with the same group:artifact[:classifier]
        // (Legacy Fabric replaces vanilla LWJGL 2 this way). Within one file nothing is dropped: 1.13 - 1.18 list
        // the same name twice, once for the classpath jar and once for its natives. Rules are applied first so that
        // an entry meant for another OS can never hide the one for this OS.
        List<Library> libraries = new ArrayList<>();
        Set<String> overridden = new HashSet<>();
        for (JsonObject json : chain) {
            JsonArray libs = Json.array(json, "libraries");
            if (libs == null) continue;
            Set<String> levelKeys = new HashSet<>();
            for (JsonElement element : libs) {
                if (!element.isJsonObject()) continue;
                Library library = new Library(element.getAsJsonObject());
                if (!Rules.allowed(library.rules(), ctx)) continue;
                String key = library.coordinate.key();
                if (overridden.contains(key)) continue;
                levelKeys.add(key);
                libraries.add(library);
            }
            overridden.addAll(levelKeys);
        }

        // Arguments: root first, then each child appends (Fabric adds JVM flags after vanilla's).
        List<JsonElement> jvm = new ArrayList<>();
        List<JsonElement> game = new ArrayList<>();
        List<JsonElement> defaultUserJvm = new ArrayList<>();
        List<JsonObject> rootFirst = new ArrayList<>(chain);
        Collections.reverse(rootFirst);
        for (JsonObject json : rootFirst) {
            JsonObject arguments = Json.object(json, "arguments");
            addAll(jvm, Json.array(arguments, "jvm"));
            addAll(game, Json.array(arguments, "game"));
            addAll(defaultUserJvm, Json.array(arguments, "default-user-jvm"));
        }

        return new ResolvedVersion(id, rootId, type == null ? "release" : type, mainClass, libraries, jvm, game,
                legacyArgs, defaultUserJvm, assetIndex, assets, javaVersion, logging, clientDownload);
    }

    private static void addAll(List<JsonElement> target, JsonArray array) {
        if (array == null) return;
        for (JsonElement e : array) target.add(e);
    }

    private static String firstString(List<JsonObject> chain, String key) {
        for (JsonObject json : chain) {
            String value = Json.string(json, key);
            if (value != null) return value;
        }
        return null;
    }

    private static JsonObject firstObject(List<JsonObject> chain, String key) {
        for (JsonObject json : chain) {
            JsonObject value = Json.object(json, key);
            if (value != null) return value;
        }
        return null;
    }
}

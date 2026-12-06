package dev.ff777.launcher.version;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.ff777.launcher.util.OsInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A library entry of a version file. Two styles exist and both are handled here:
 * <ul>
 *   <li>Mojang style: {@code downloads.artifact} / {@code downloads.classifiers} with url, path, sha1 and size.</li>
 *   <li>Maven style (Fabric, Legacy Fabric): only {@code name} and a repository {@code url}.</li>
 * </ul>
 */
public final class Library {
    public static final String MOJANG_LIBRARIES = "https://libraries.minecraft.net/";

    private final JsonObject json;
    public final MavenCoordinate coordinate;

    public Library(JsonObject json) {
        this.json = json;
        this.coordinate = MavenCoordinate.parse(Json.string(json, "name"));
    }

    public String name() {
        return Json.string(json, "name");
    }

    public JsonArray rules() {
        return Json.array(json, "rules");
    }

    public boolean hasNatives() {
        return Json.object(json, "natives") != null;
    }

    /** The jar that goes on the classpath, or null when this entry only carries native libraries. */
    public Artifact artifact() {
        JsonObject downloads = Json.object(json, "downloads");
        if (downloads != null) {
            JsonObject artifact = Json.object(downloads, "artifact");
            if (artifact != null) return fromDownload(artifact, coordinate);
            if (hasNatives()) return null;
            // Old entries with "downloads" but no "artifact" and no natives: fall back to the Maven layout.
        } else if (hasNatives()) {
            return null;
        }
        String base = repository();
        String path = coordinate.path();
        return new Artifact(path, base + path, Json.string(json, "sha1"), Json.number(json, "size", -1));
    }

    /** The jar holding this platform's native libraries, or null when there is none for it. */
    public Artifact nativeArtifact(OsInfo os) {
        JsonObject natives = Json.object(json, "natives");
        if (natives == null) return null;
        String classifier = Json.string(natives, os.family.mojangName);
        if (classifier == null) return null;
        classifier = classifier.replace("${arch}", os.bits());
        MavenCoordinate nativeCoordinate = coordinate.withClassifier(classifier);

        JsonObject classifiers = Json.object(Json.object(json, "downloads"), "classifiers");
        if (classifiers != null) {
            JsonObject download = Json.object(classifiers, classifier);
            if (download != null) return fromDownload(download, nativeCoordinate);
        }
        String path = nativeCoordinate.path();
        return new Artifact(path, repository() + path, null, -1);
    }

    /** Entry-name prefixes that must not be extracted from the natives jar (usually {@code META-INF/}). */
    public List<String> extractExcludes() {
        JsonArray exclude = Json.array(Json.object(json, "extract"), "exclude");
        if (exclude == null) return Collections.emptyList();
        List<String> out = new ArrayList<>();
        for (JsonElement e : exclude) {
            if (e.isJsonPrimitive()) out.add(e.getAsString());
        }
        return out;
    }

    private String repository() {
        String url = Json.string(json, "url");
        if (url == null || url.isEmpty()) url = MOJANG_LIBRARIES;
        return url.endsWith("/") ? url : url + "/";
    }

    private static Artifact fromDownload(JsonObject download, MavenCoordinate coordinate) {
        String path = Json.string(download, "path");
        if (path == null || path.isEmpty()) path = coordinate.path();
        String url = Json.string(download, "url");
        return new Artifact(path, url == null ? "" : url, Json.string(download, "sha1"), Json.number(download, "size", -1));
    }

    @Override
    public String toString() {
        return name();
    }
}

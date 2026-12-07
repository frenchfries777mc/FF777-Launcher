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
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The parts of the Modrinth API v2 the launcher needs. */
public final class ModrinthClient {
    public static final String API = "https://api.modrinth.com/v2";

    public record Dependency(String projectId, String versionId, String type) {
    }

    public record ModVersion(String projectId, String versionId, String versionNumber, String versionType,
                             String fileName, String url, String sha512, String sha1, long size,
                             List<Dependency> dependencies) {
    }

    /** Sort orders of the search API. */
    public enum Sort {
        RELEVANCE("relevance"), DOWNLOADS("downloads"), FOLLOWS("follows"), NEWEST("newest"), UPDATED("updated");

        public final String index;

        Sort(String index) {
            this.index = index;
        }
    }

    /**
     * One search. {@code loader} is a Modrinth category (fabric, legacy-fabric, iris) or null for none;
     * {@code gameVersion} null means any version.
     */
    public record SearchQuery(String text, ContentType type, String gameVersion, String loader, Sort sort, int offset,
                              int limit) {
    }

    public record SearchHit(String projectId, String slug, String title, String description, String author,
                            String iconUrl, String featuredImage, long downloads, long follows, List<String> categories,
                            String license, String updated) {
        public ShaderGrade.Range shaderGrade() {
            return ShaderGrade.range(categories);
        }

        /** Resolution of a resource pack ("16x", "32x", ...), or null. */
        public String resolution() {
            for (String c : categories) {
                if (c.matches("\\d+x[-+]?")) return c.replace("-", "").replace("+", "");
            }
            return null;
        }
    }

    public record SearchPage(List<SearchHit> hits, int offset, int total) {
        public boolean hasMore() {
            return offset + hits.size() < total;
        }
    }

    /** {@code url} is a small preview; {@code rawUrl} the full-size original, when Modrinth has one. */
    public record GalleryImage(String url, String rawUrl, String title) {
        public String best() {
            return rawUrl != null ? rawUrl : url;
        }
    }

    /** Details shown in the preview: images, links and what the project supports. */
    public record Project(String id, String slug, String type, String title, String description, String iconUrl,
                          List<GalleryImage> gallery, List<String> gameVersions, List<String> loaders, String license,
                          String sourceUrl, long downloads) {
        public String pageUrl() {
            return "https://modrinth.com/" + type + "/" + slug;
        }
    }

    private final Http http;
    private final String api;

    public ModrinthClient(Http http) {
        this(http, API);
    }

    /** {@code api} is the API base URL; tests point it at a local server. */
    public ModrinthClient(Http http, String api) {
        this.http = http;
        this.api = api;
    }

    public SearchPage search(SearchQuery q) throws IOException {
        List<String> facets = new ArrayList<>();
        facets.add("[\"project_type:" + q.type().modrinthType + "\"]");
        if (q.gameVersion() != null) facets.add("[\"versions:" + facetValue(q.gameVersion()) + "\"]");
        if (q.loader() != null) facets.add("[\"categories:" + facetValue(q.loader()) + "\"]");
        String url = api + "/search?limit=" + Math.max(1, Math.min(q.limit(), 100))
                + "&offset=" + Math.max(0, q.offset())
                + "&index=" + (q.sort() == null ? Sort.RELEVANCE : q.sort()).index
                + "&facets=" + encode("[" + String.join(",", facets) + "]");
        String text = q.text() == null ? "" : q.text().strip();
        if (!text.isEmpty()) url += "&query=" + encode(text.length() > 100 ? text.substring(0, 100) : text);
        return parseSearch(http.getJson(url).getAsJsonObject());
    }

    static SearchPage parseSearch(JsonObject json) {
        List<SearchHit> hits = new ArrayList<>();
        JsonArray array = Json.array(json, "hits");
        if (array != null) {
            for (JsonElement e : array) {
                if (!e.isJsonObject()) continue;
                JsonObject h = e.getAsJsonObject();
                String id = Json.string(h, "project_id");
                if (id == null || !id.matches("[A-Za-z0-9]+")) continue;
                hits.add(new SearchHit(id, Json.string(h, "slug"), orEmpty(Json.string(h, "title")),
                        orEmpty(Json.string(h, "description")), orEmpty(Json.string(h, "author")),
                        blankToNull(Json.string(h, "icon_url")), blankToNull(Json.string(h, "featured_gallery")),
                        Json.number(h, "downloads", 0), Json.number(h, "follows", 0), strings(Json.array(h, "categories")),
                        Json.string(h, "license"), Json.string(h, "date_modified")));
            }
        }
        return new SearchPage(hits, (int) Json.number(json, "offset", 0), (int) Json.number(json, "total_hits", hits.size()));
    }

    public Project project(String idOrSlug) throws IOException {
        if (!idOrSlug.matches("[A-Za-z0-9_.-]+")) throw new IOException("Bad project: " + idOrSlug);
        return parseProject(http.getJson(api + "/project/" + idOrSlug).getAsJsonObject());
    }

    static Project parseProject(JsonObject p) {
        List<GalleryImage> gallery = new ArrayList<>();
        JsonArray images = Json.array(p, "gallery");
        if (images != null) {
            List<JsonObject> sorted = new ArrayList<>();
            for (JsonElement e : images) if (e.isJsonObject()) sorted.add(e.getAsJsonObject());
            // Featured image first, then Modrinth's own order.
            sorted.sort((a, b) -> {
                int f = Boolean.compare(Json.bool(b, "featured"), Json.bool(a, "featured"));
                return f != 0 ? f : Long.compare(Json.number(a, "ordering", 0), Json.number(b, "ordering", 0));
            });
            for (JsonObject img : sorted) {
                String url = Json.string(img, "url");
                if (url != null) {
                    gallery.add(new GalleryImage(url, blankToNull(Json.string(img, "raw_url")), Json.string(img, "title")));
                }
            }
        }
        JsonObject license = Json.object(p, "license");
        return new Project(Json.string(p, "id"), Json.string(p, "slug"), Json.string(p, "project_type"),
                orEmpty(Json.string(p, "title")), orEmpty(Json.string(p, "description")),
                blankToNull(Json.string(p, "icon_url")), gallery, strings(Json.array(p, "game_versions")),
                strings(Json.array(p, "loaders")), license == null ? null : Json.string(license, "id"),
                Json.string(p, "source_url"), Json.number(p, "downloads", 0));
    }

    /** The Modrinth versions files with these SHA-512 hashes belong to; files Modrinth does not know are absent. */
    public Map<String, ModVersion> versionsByHash(Collection<String> sha512) throws IOException {
        if (sha512.isEmpty()) return Map.of();
        JsonObject body = new JsonObject();
        body.add("hashes", array(sha512));
        body.addProperty("algorithm", "sha512");
        return parseHashMap(post("/version_files", body));
    }

    /** Newest version for each file (by SHA-512) for this loader and game version. */
    public Map<String, ModVersion> latestByHash(Collection<String> sha512, String loader, String gameVersion)
            throws IOException {
        if (sha512.isEmpty()) return Map.of();
        JsonObject body = new JsonObject();
        body.add("hashes", array(sha512));
        body.addProperty("algorithm", "sha512");
        body.add("loaders", array(List.of(loader)));
        body.add("game_versions", array(List.of(gameVersion)));
        return parseHashMap(post("/version_files/update", body));
    }

    private JsonElement post(String path, JsonObject body) throws IOException {
        Http.Response r = http.send("POST", api + path, Map.of(), "application/json", body.toString());
        if (!r.ok()) throw new IOException("Modrinth answered HTTP " + r.status() + " for " + path);
        return r.json();
    }

    static Map<String, ModVersion> parseHashMap(JsonElement json) {
        Map<String, ModVersion> out = new HashMap<>();
        if (json == null || !json.isJsonObject()) return out;
        for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
            if (!e.getValue().isJsonObject()) continue;
            ModVersion v = parse(e.getValue().getAsJsonObject());
            if (v != null) out.put(e.getKey().toLowerCase(Locale.ROOT), v);
        }
        return out;
    }

    /** Best version of a project for this game version and loader, or null when there is none. */
    public ModVersion best(String projectIdOrSlug, String gameVersion, String loader) throws IOException {
        if (!projectIdOrSlug.matches("[A-Za-z0-9_.-]+")) throw new IOException("Bad project: " + projectIdOrSlug);
        String url = api + "/project/" + projectIdOrSlug + "/version"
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
        JsonElement json = http.getJson(api + "/version/" + versionId);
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

    private static JsonArray array(Collection<String> values) {
        JsonArray a = new JsonArray();
        for (String v : values) a.add(v);
        return a;
    }

    private static List<String> strings(JsonArray array) {
        List<String> out = new ArrayList<>();
        if (array == null) return out;
        for (JsonElement e : array) {
            if (e.isJsonPrimitive()) out.add(e.getAsString());
        }
        return out;
    }

    private static String orEmpty(String s) {
        return s == null ? "" : s;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }

    /** Facet values are put inside a JSON string; keep them to version-like text. */
    private static String facetValue(String s) {
        if (!s.matches("[A-Za-z0-9_.+-]+")) throw new IllegalArgumentException("Bad filter: " + s);
        return s;
    }

    private static String encode(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}

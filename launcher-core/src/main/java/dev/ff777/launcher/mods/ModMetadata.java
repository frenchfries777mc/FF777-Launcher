package dev.ff777.launcher.mods;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.ff777.launcher.version.Json;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * What a mod jar says about itself in {@code fabric.mod.json}, plus the Java packages it ships. The crash helper
 * uses the mixin config names and packages to tell which mod a stack trace or mixin error points at.
 */
public record ModMetadata(String id, String name, String version, List<String> mixinConfigs, Set<String> packages,
                          List<String> provides) {
    private static final long MAX_JSON = 1 << 20;

    /** Reads a mod jar; null when it is not a Fabric mod or cannot be read. */
    public static ModMetadata read(Path jar) {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            ZipEntry entry = zip.getEntry("fabric.mod.json");
            if (entry == null || entry.getSize() > MAX_JSON) return null;
            JsonObject json;
            try (InputStream in = zip.getInputStream(entry)) {
                json = Json.parse(new String(in.readNBytes((int) MAX_JSON), StandardCharsets.UTF_8)).getAsJsonObject();
            }
            Set<String> packages = new LinkedHashSet<>();
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                String name = entries.nextElement().getName();
                if (!name.endsWith(".class") || name.startsWith("META-INF/")) continue;
                String pkg = packageRoot(name);
                if (pkg != null) packages.add(pkg);
            }
            return parse(json, packages);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    static ModMetadata parse(JsonObject json, Set<String> packages) {
        String id = Json.string(json, "id");
        if (id == null) return null;
        String name = Json.string(json, "name");
        List<String> mixins = new ArrayList<>();
        JsonArray array = Json.array(json, "mixins");
        if (array != null) {
            for (JsonElement e : array) {
                if (e.isJsonPrimitive()) mixins.add(e.getAsString());
                else if (e.isJsonObject() && Json.string(e.getAsJsonObject(), "config") != null) {
                    mixins.add(Json.string(e.getAsJsonObject(), "config"));
                }
            }
        }
        List<String> provides = new ArrayList<>();
        JsonArray p = Json.array(json, "provides");
        if (p != null) for (JsonElement e : p) if (e.isJsonPrimitive()) provides.add(e.getAsString());
        return new ModMetadata(id, name == null || name.isBlank() ? id : name, Json.string(json, "version"), mixins,
                packages, provides);
    }

    /**
     * The first three package segments of a class file ({@code me/jellysquid/mods/sodium/X.class} becomes
     * {@code me.jellysquid.mods}), or two when the class sits that shallow. Enough to tell mods apart without
     * storing every package.
     */
    static String packageRoot(String classFile) {
        String[] parts = classFile.split("/");
        if (parts.length < 3) return null;
        int depth = Math.min(parts.length - 1, 3);
        // Mods often live at depth 4 under shared prefixes like net.fabricmc.fabric or dev.<author>.<mod>.
        if (parts.length > 4) depth = 4;
        return String.join(".", java.util.Arrays.copyOf(parts, depth));
    }
}

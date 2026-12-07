package dev.ff777.launcher.perf;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.ff777.launcher.util.GameVersions;
import dev.ff777.launcher.version.Json;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Writes a {@link PerformancePreset} into an instance's game folder: {@code options.txt}, and where present the
 * Sodium and Iris settings. Option names and formats changed over the years, so each key is written in the form the
 * game version reads, and keys a version does not know are left out.
 */
public final class PresetApplier {
    /** What the game jar says about itself; {@code dataVersion} is null for versions before 1.14. */
    public record GameInfo(String gameVersion, Integer dataVersion, boolean graphicsPresets) {
        /** Reads {@code version.json} and looks for the 26.x graphics preset class inside the client jar. */
        public static GameInfo read(String gameVersion, Path clientJar) {
            Integer data = null;
            boolean presets = false;
            if (clientJar != null && Files.isRegularFile(clientJar)) {
                try (ZipFile zip = new ZipFile(clientJar.toFile())) {
                    ZipEntry v = zip.getEntry("version.json");
                    if (v != null) {
                        try (InputStream in = zip.getInputStream(v)) {
                            JsonObject json = Json.parse(new String(in.readNBytes(1 << 16), StandardCharsets.UTF_8)).getAsJsonObject();
                            long world = Json.number(json, "world_version", -1);
                            if (world > 0) data = (int) world;
                        }
                    }
                    presets = zip.getEntry("net/minecraft/client/GraphicsPreset.class") != null;
                } catch (IOException | RuntimeException e) {
                    // Fall back to rules by version number.
                }
            }
            return new GameInfo(gameVersion, data, presets);
        }
    }

    /** What changed, for the confirmation message. */
    public record Result(List<String> optionKeys, boolean createdOptions, boolean sodiumChanged, boolean shadersTurnedOff) {
    }

    private PresetApplier() {
    }

    public static Result apply(Path gameDir, GameInfo game, PerformancePreset preset) throws IOException {
        Path optionsPath = gameDir.resolve("options.txt");
        OptionsFile options = OptionsFile.load(optionsPath);
        boolean created = options.isEmpty();
        List<String> changed = write(options, game, preset);
        options.save(optionsPath);
        boolean sodium = applySodium(gameDir.resolve("config").resolve("sodium-options.json"), preset);
        boolean shadersOff = preset == PerformancePreset.LOW && turnOffShaders(gameDir);
        return new Result(changed, created, sodium, shadersOff);
    }

    /** Sets the preset's keys in {@code options}; returns the keys written. */
    static List<String> write(OptionsFile o, GameInfo game, PerformancePreset p) {
        String v = game.gameVersion();
        List<String> keys = new ArrayList<>();
        if (o.isEmpty() && game.dataVersion() != null) {
            // Without a data version the game would run its option upgrades over values already in the new format.
            o.set("version", String.valueOf(game.dataVersion()));
        }
        put(o, keys, "renderDistance", String.valueOf(p.renderDistance));
        if (supported(o, "simulationDistance", GameVersions.atLeast(v, "1.18"))) {
            put(o, keys, "simulationDistance", String.valueOf(p.simulationDistance));
        }
        put(o, keys, "particles", String.valueOf(p.particles));
        put(o, keys, "entityShadows", String.valueOf(p.fancy));
        put(o, keys, "mipmapLevels", String.valueOf(p.mipmaps));

        // Smooth lighting: 0/1/2 before 1.19, true/false since.
        String ao = o.get("ao");
        boolean aoBoolean = ao != null ? (ao.equals("true") || ao.equals("false")) : GameVersions.atLeast(v, "1.19");
        put(o, keys, "ao", aoBoolean ? String.valueOf(p.fancy) : (p.fancy ? "2" : "0"));

        boolean presets = game.graphicsPresets() || o.has("graphicsPreset");
        if (presets) {
            // 26.x: the preset is only a label the options screen fills the settings from; the settings below are
            // what the game uses, so the label says "custom".
            o.setText("graphicsPreset", "custom", true);
            keys.add("graphicsPreset");
            put(o, keys, "cutoutLeaves", String.valueOf(p.fancy));
            put(o, keys, "improvedTransparency", "false");
            put(o, keys, "weatherRadius", String.valueOf(p.weatherRadius));
            put(o, keys, "cloudRange", String.valueOf(p.cloudRange));
            put(o, keys, "textureFiltering", p == PerformancePreset.LOW ? "0" : "1");
        } else if (supported(o, "graphicsMode", GameVersions.atLeast(v, "1.16"))) {
            // Fabulous (2) is left alone when the player chose it and the preset wants fancy graphics.
            String mode = o.get("graphicsMode");
            if (!(p.fancy && "2".equals(mode))) put(o, keys, "graphicsMode", p.fancy ? "1" : "0");
        } else {
            put(o, keys, "fancyGraphics", String.valueOf(p.fancy));
        }
        if (supported(o, "biomeBlendRadius", GameVersions.atLeast(v, "1.13"))) {
            put(o, keys, "biomeBlendRadius", String.valueOf(p.biomeBlend));
        }
        if (supported(o, "entityDistanceScaling", GameVersions.atLeast(v, "1.16"))) {
            put(o, keys, "entityDistanceScaling", String.valueOf(p.entityDistance));
        }
        if (o.has("renderClouds")) {
            // Written only when the game wrote it before: older versions store it without quotes.
            o.setText("renderClouds", switch (p) {
                case LOW -> "false";
                case BALANCED -> "fast";
                case HIGH -> "true";
            }, false);
            keys.add("renderClouds");
        }
        return keys;
    }

    private static boolean supported(OptionsFile o, String key, boolean byVersion) {
        return o.has(key) || byVersion;
    }

    private static void put(OptionsFile o, List<String> keys, String key, String value) {
        o.set(key, value);
        keys.add(key);
    }

    /**
     * Sodium's own settings differ between its versions, so only keys that already exist are changed: quality
     * options follow the preset, and the culling and animation savings are switched on for every preset.
     */
    static boolean applySodium(Path file, PerformancePreset p) throws IOException {
        if (!Files.isRegularFile(file)) return false;
        JsonObject root;
        try {
            root = Json.parse(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException | RuntimeException e) {
            return false;
        }
        boolean changed = false;
        JsonObject quality = Json.object(root, "quality");
        if (quality != null) {
            String q = p == PerformancePreset.LOW ? "FAST" : "DEFAULT";
            changed |= replace(quality, "weather_quality", new JsonPrimitive(q));
            changed |= replace(quality, "leaves_quality", new JsonPrimitive(q));
            changed |= replace(quality, "enable_vignette", new JsonPrimitive(p != PerformancePreset.LOW));
        }
        JsonObject performance = Json.object(root, "performance");
        if (performance != null) {
            for (String key : List.of("animate_only_visible_textures", "use_entity_culling", "use_fog_occlusion",
                    "use_block_face_culling")) {
                changed |= replace(performance, key, new JsonPrimitive(true));
            }
        }
        if (changed) Files.writeString(file, Json.GSON.toJson(root), StandardCharsets.UTF_8);
        return changed;
    }

    private static boolean replace(JsonObject obj, String key, JsonElement value) {
        if (!obj.has(key) || obj.get(key).equals(value)) return false;
        obj.add(key, value);
        return true;
    }

    /** Iris keeps the chosen pack; only the switch is turned off, so the player can turn it back on in game. */
    public static boolean turnOffShaders(Path gameDir) throws IOException {
        return setIris(gameDir, "enableShaders", "false");
    }

    /** Selects a shader pack (a file or folder name in {@code shaderpacks}) and turns shaders on. */
    public static void useShaderPack(Path gameDir, String pack) throws IOException {
        setIris(gameDir, "shaderPack", pack);
        setIris(gameDir, "enableShaders", "true");
    }

    /** The selected shader pack when shaders are on, or null. */
    public static String activeShaderPack(Path gameDir) {
        Properties p = irisProperties(gameDir.resolve("config").resolve("iris.properties"));
        if (!"true".equalsIgnoreCase(p.getProperty("enableShaders", "true"))) return null;
        String pack = p.getProperty("shaderPack", "");
        return pack.isBlank() ? null : pack;
    }

    private static boolean setIris(Path gameDir, String key, String value) throws IOException {
        Path file = gameDir.resolve("config").resolve("iris.properties");
        Properties p = irisProperties(file);
        if (value.equals(p.getProperty(key))) return false;
        p.setProperty(key, value);
        Files.createDirectories(file.getParent());
        try (Writer out = Files.newBufferedWriter(file, StandardCharsets.ISO_8859_1)) {
            p.store(out, "This file stores configuration options for Iris, such as the currently active shaderpack");
        }
        return true;
    }

    private static Properties irisProperties(Path file) {
        Properties p = new Properties();
        if (Files.isRegularFile(file)) {
            try (Reader in = Files.newBufferedReader(file, StandardCharsets.ISO_8859_1)) {
                p.load(in);
            } catch (IOException e) {
                // Treated as empty.
            }
        }
        return p;
    }

    /** Resource packs the game loads, from {@code options.txt} (later entries win). */
    public static List<String> resourcePacks(OptionsFile o) {
        List<String> out = new ArrayList<>();
        String raw = o.get("resourcePacks");
        if (raw == null) return out;
        try {
            for (JsonElement e : Json.parse(raw).getAsJsonArray()) out.add(e.getAsString());
        } catch (IOException | RuntimeException e) {
            // A list the game could not read either.
        }
        return out;
    }

    /**
     * Turns a resource pack in {@code resourcepacks} on or off. Since 1.13 the game names them {@code file/<name>};
     * older versions use the bare file name.
     */
    public static void setResourcePack(Path gameDir, GameInfo game, String fileName, boolean on) throws IOException {
        Path path = gameDir.resolve("options.txt");
        OptionsFile o = OptionsFile.load(path);
        if (o.isEmpty() && game.dataVersion() != null) o.set("version", String.valueOf(game.dataVersion()));
        List<String> packs = resourcePacks(o);
        boolean prefixed = packs.stream().anyMatch(s -> s.startsWith("file/") || s.equals("vanilla"))
                || (packs.isEmpty() && GameVersions.atLeast(game.gameVersion(), "1.13"));
        String entry = prefixed ? "file/" + fileName : fileName;
        packs.removeIf(s -> s.equals(entry));
        if (on) packs.add(entry);
        com.google.gson.JsonArray array = new com.google.gson.JsonArray();
        for (String s : packs) array.add(s);
        o.set("resourcePacks", array.toString());
        o.save(path);
    }

    public static boolean resourcePackOn(Path gameDir, String fileName) {
        try {
            List<String> packs = resourcePacks(OptionsFile.load(gameDir.resolve("options.txt")));
            return packs.contains("file/" + fileName) || packs.contains(fileName);
        } catch (IOException e) {
            return false;
        }
    }
}

package dev.ff777.launcher.version;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Null-tolerant helpers for reading loosely structured JSON (version files differ a lot between eras). */
public final class Json {
    public static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private Json() {
    }

    public static JsonObject read(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonElement element = JsonParser.parseReader(reader);
            if (!element.isJsonObject()) throw new IOException("Not a JSON object: " + file);
            return element.getAsJsonObject();
        } catch (RuntimeException e) {
            throw new IOException("Invalid JSON in " + file + ": " + e.getMessage(), e);
        }
    }

    public static JsonElement parse(String text) throws IOException {
        try {
            return JsonParser.parseString(text);
        } catch (RuntimeException e) {
            throw new IOException("Invalid JSON: " + e.getMessage(), e);
        }
    }

    public static String string(JsonObject obj, String key) {
        if (obj == null) return null;
        JsonElement e = obj.get(key);
        return e != null && e.isJsonPrimitive() ? e.getAsString() : null;
    }

    public static long number(JsonObject obj, String key, long fallback) {
        if (obj == null) return fallback;
        JsonElement e = obj.get(key);
        if (e == null || !e.isJsonPrimitive()) return fallback;
        try {
            return e.getAsLong();
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    public static boolean bool(JsonObject obj, String key) {
        if (obj == null) return false;
        JsonElement e = obj.get(key);
        return e != null && e.isJsonPrimitive() && e.getAsBoolean();
    }

    public static JsonObject object(JsonObject obj, String key) {
        if (obj == null) return null;
        JsonElement e = obj.get(key);
        return e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
    }

    public static JsonArray array(JsonObject obj, String key) {
        if (obj == null) return null;
        JsonElement e = obj.get(key);
        return e != null && e.isJsonArray() ? e.getAsJsonArray() : null;
    }
}

package dev.ff777.launcher.app;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Launcher preferences, stored as {@code launcher-settings.json} in the data folder. */
public final class AppSettings {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** {@code auto}, {@code ko} or {@code en}. */
    public String language = "auto";
    public String selectedInstance;
    /** Offline player name, used only in development builds. */
    public String offlineName = "Player";
    /** Development builds: play offline even when a Microsoft account is signed in. */
    public boolean useOffline;
    /** Default heap for new instances in MiB; null means the version's recommendation. */
    public Integer memoryMb;
    /** Keep the launcher window open while playing (otherwise it is minimized). */
    public boolean keepOpen = true;

    public static AppSettings load(Path file) {
        if (Files.isRegularFile(file)) {
            try {
                AppSettings s = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), AppSettings.class);
                if (s != null) return s.sanitized();
            } catch (IOException | JsonParseException e) {
                // A broken settings file must not stop the launcher; start with defaults.
            }
        }
        return new AppSettings();
    }

    private AppSettings sanitized() {
        if (language == null || !(language.equals("auto") || language.equals("ko") || language.equals("en"))) language = "auto";
        if (offlineName == null || !offlineName.matches("[A-Za-z0-9_]{3,16}")) offlineName = "Player";
        if (memoryMb != null && (memoryMb < 512 || memoryMb > 65536)) memoryMb = null;
        return this;
    }

    public void save(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(temp, GSON.toJson(this), StandardCharsets.UTF_8);
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
    }
}

package dev.ff777.launcher.app;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

import dev.ff777.launcher.launch.ServerAddress;

/** Launcher preferences, stored as {@code launcher-settings.json} in the data folder. */
public final class AppSettings {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** {@code auto}, {@code ko} or {@code en}. */
    public String language = "auto";
    /** {@code light} or {@code dark}. */
    public String theme = "light";
    public String selectedInstance;
    /** Offline player name, used only in development builds. */
    public String offlineName = "Player";
    /** Development builds: play offline even when a Microsoft account is signed in. */
    public boolean useOffline;
    /** Default heap for new instances in MiB; null means the version's recommendation. */
    public Integer memoryMb;
    /** Keep the launcher window open while playing (otherwise it is minimized). */
    public boolean keepOpen = true;
    /** Favourite servers, joined straight from the launcher. */
    public List<ServerEntry> servers = new ArrayList<>();
    /** Zip the worlds that changed after each game (kept next to the instance). */
    public boolean worldBackups = true;
    /** Backups kept per world; older ones are deleted. */
    public int backupKeep = 5;
    /** Ask GitHub for a newer launcher at start. */
    public boolean checkUpdates = true;

    /** A favourite server. {@code instance} null means the selected instance. */
    public static final class ServerEntry {
        public String name;
        public String address;
        public String instance;

        public ServerEntry() {
        }

        public ServerEntry(String name, String address, String instance) {
            this.name = name;
            this.address = address;
            this.instance = instance;
        }
    }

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
        if (!"dark".equals(theme)) theme = "light";
        if (offlineName == null || !offlineName.matches("[A-Za-z0-9_]{3,16}")) offlineName = "Player";
        if (memoryMb != null && (memoryMb < 512 || memoryMb > 65536)) memoryMb = null;
        if (backupKeep < 1 || backupKeep > 50) backupKeep = 5;
        List<ServerEntry> clean = new ArrayList<>();
        if (servers != null) {
            for (ServerEntry e : servers) {
                if (e == null) continue;
                String address = ServerAddress.normalize(e.address);
                if (address == null || clean.size() >= 100) continue;
                String name = e.name == null || e.name.isBlank() ? address : e.name.strip();
                if (name.length() > 48) name = name.substring(0, 48);
                String instance = e.instance != null && e.instance.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,63}") ? e.instance : null;
                clean.add(new ServerEntry(name, address, instance));
            }
        }
        servers = clean;
        return this;
    }

    public void save(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(temp, GSON.toJson(this), StandardCharsets.UTF_8);
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
    }
}

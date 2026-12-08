package dev.ff777.launcher.instance;

import java.util.ArrayList;
import java.util.List;

/** One game setup: a Minecraft version, an optional loader, its mods and its own game folder. Stored as JSON. */
public final class Instance {
    public static final int FORMAT = 1;

    public int formatVersion = FORMAT;
    public String name;
    /** Vanilla version id, e.g. {@code 26.3}. */
    public String gameVersion;
    /** {@code none}, {@code fabric} or {@code legacy-fabric}. */
    public String loader = "none";
    public String loaderVersion;
    /** The version id that is launched: the loader profile id, or the vanilla id without a loader. */
    public String versionId;
    /** Maximum heap in MiB; null means the version's own default (or 2048). */
    public Integer memoryMb;
    /** A Java executable chosen by the user; null means the Mojang runtime the version asks for. */
    public String javaPath;
    public List<InstalledMod> mods = new ArrayList<>();

    /** Last performance preset applied by the launcher ({@code low}, {@code balanced}, {@code high}), or null. */
    public String preset;

    /** Total time this instance's game has been running, in seconds (counted by the launcher). */
    public long playSeconds;
    /** When the game of this instance last stopped, in epoch milliseconds, or null if never played. */
    public Long lastPlayed;

    /** A file the launcher put into the game folder: a mod, shader pack or resource pack. */
    public static final class InstalledMod {
        /** Modrinth project type for shader and resource packs; null for mods (and in files from older launchers). */
        public String type;
        /** {@code modrinth} or {@code local}. */
        public String source;
        /** Name shown in the launcher, from Modrinth; null shows the name inside the file. */
        public String title;
        /** Modrinth project id, or the file name for local mods. */
        public String projectId;
        public String versionId;
        public String versionNumber;
        /** {@code release}, {@code beta} or {@code alpha}. */
        public String versionType;
        public String fileName;
        public String sha512;
    }

    /** True when a mod file starting with {@code prefix} (e.g. "sodium") is installed. */
    public boolean hasModFile(String prefix) {
        for (InstalledMod mod : mods) {
            if (mod.type != null) continue;
            if (mod.fileName != null && mod.fileName.toLowerCase(java.util.Locale.ROOT).startsWith(prefix)) return true;
        }
        return false;
    }

    public InstalledMod findFile(String fileName) {
        for (InstalledMod mod : mods) {
            if (fileName.equals(mod.fileName)) return mod;
        }
        return null;
    }

    public InstalledMod findMod(String projectId) {
        for (InstalledMod mod : mods) {
            if (projectId.equals(mod.projectId)) return mod;
        }
        return null;
    }
}

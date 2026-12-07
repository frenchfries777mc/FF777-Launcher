package dev.ff777.launcher.mods;

import java.util.Locale;

/** What can be added to an instance from Modrinth, and where each kind lives in the game folder. */
public enum ContentType {
    MOD("mod", "mods", ".jar"),
    SHADER("shader", "shaderpacks", ".zip"),
    RESOURCE_PACK("resourcepack", "resourcepacks", ".zip");

    /** Modrinth's {@code project_type}. */
    public final String modrinthType;
    /** Folder inside the game directory. */
    public final String folder;
    /** Extension of an enabled file. */
    public final String extension;

    /** Suffix that hides a file from the game without deleting it. */
    public static final String DISABLED = ".disabled";

    ContentType(String modrinthType, String folder, String extension) {
        this.modrinthType = modrinthType;
        this.folder = folder;
        this.extension = extension;
    }

    public static ContentType byModrinthType(String type) {
        for (ContentType t : values()) {
            if (t.modrinthType.equals(type)) return t;
        }
        return null;
    }

    /** True for a file name this type uses, enabled or disabled. */
    public boolean accepts(String fileName) {
        String lower = fileName.toLowerCase(Locale.ROOT);
        if (lower.endsWith(DISABLED)) lower = lower.substring(0, lower.length() - DISABLED.length());
        return lower.endsWith(extension);
    }

    /**
     * Modrinth "loader" to ask versions for. Shader packs are tagged with the shader loader (Iris), resource packs
     * with "minecraft"; mods with the instance's mod loader.
     */
    public String modrinthLoader(String instanceLoader) {
        return switch (this) {
            case MOD -> instanceLoader;
            case SHADER -> "iris";
            case RESOURCE_PACK -> "minecraft";
        };
    }
}

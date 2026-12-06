package dev.ff777.launcher.install;

import java.util.Locale;

/** Mod loaders the launcher can install. Fabric covers 1.14+, Legacy Fabric covers 1.3.1 - 1.13.2. */
public enum LoaderType {
    NONE("none", null),
    FABRIC("fabric", "https://meta.fabricmc.net/v2"),
    LEGACY_FABRIC("legacy-fabric", "https://meta.legacyfabric.net/v2");

    public final String id;
    /** Base URL of the loader's meta API, or null. */
    public final String meta;

    LoaderType(String id, String meta) {
        this.id = id;
        this.meta = meta;
    }

    public static LoaderType byId(String id) {
        String wanted = id == null ? "none" : id.toLowerCase(Locale.ROOT);
        for (LoaderType type : values()) {
            if (type.id.equals(wanted)) return type;
        }
        throw new IllegalArgumentException("Unknown loader: " + id + " (none, fabric, legacy-fabric)");
    }
}

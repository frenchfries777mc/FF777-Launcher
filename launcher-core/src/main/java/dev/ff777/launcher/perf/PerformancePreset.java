package dev.ff777.launcher.perf;

import java.util.Locale;

/** The three performance presets of PLAN §4.1. */
public enum PerformancePreset {
    /** Short view distance, fast graphics, fewer particles, shaders off: for older or integrated graphics. */
    LOW(6, 5, 2, false, 0, 2, 0.75, 3, 32),
    /** A middle ground that keeps the game looking like Minecraft. */
    BALANCED(10, 8, 1, true, 1, 4, 1.0, 7, 64),
    /** Long view distance and full effects, for gaming PCs. */
    HIGH(16, 12, 0, true, 2, 4, 1.0, 10, 64);

    public final int renderDistance;
    public final int simulationDistance;
    /** 0 all, 1 decreased, 2 minimal. */
    public final int particles;
    /** Fancy graphics, smooth lighting, entity shadows. */
    public final boolean fancy;
    public final int biomeBlend;
    public final int mipmaps;
    public final double entityDistance;
    public final int weatherRadius;
    public final int cloudRange;

    PerformancePreset(int renderDistance, int simulationDistance, int particles, boolean fancy, int biomeBlend,
                      int mipmaps, double entityDistance, int weatherRadius, int cloudRange) {
        this.renderDistance = renderDistance;
        this.simulationDistance = simulationDistance;
        this.particles = particles;
        this.fancy = fancy;
        this.biomeBlend = biomeBlend;
        this.mipmaps = mipmaps;
        this.entityDistance = entityDistance;
        this.weatherRadius = weatherRadius;
        this.cloudRange = cloudRange;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static PerformancePreset byId(String id) {
        for (PerformancePreset p : values()) {
            if (p.id().equalsIgnoreCase(id)) return p;
        }
        return null;
    }
}

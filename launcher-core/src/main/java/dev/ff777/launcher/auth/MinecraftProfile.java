package dev.ff777.launcher.auth;

import java.util.UUID;

/**
 * The player's Java Edition profile: what other players see. {@code skinUrl} may be null; {@code skinVariant} is
 * {@code classic} or {@code slim} (null when unknown).
 */
public record MinecraftProfile(UUID id, String name, String skinUrl, String skinVariant) {
    public MinecraftProfile(UUID id, String name, String skinUrl) {
        this(id, name, skinUrl, null);
    }
}

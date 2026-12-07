package dev.ff777.launcher.auth;

import java.util.UUID;

/** The player's Java Edition profile: what other players see. {@code skinUrl} may be null. */
public record MinecraftProfile(UUID id, String name, String skinUrl) {
}

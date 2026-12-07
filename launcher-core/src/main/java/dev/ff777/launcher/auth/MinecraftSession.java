package dev.ff777.launcher.auth;

/** A signed-in Minecraft session, valid until {@code expiresAtMillis}. Kept in memory only. */
public record MinecraftSession(MinecraftProfile profile, String accessToken, String xuid, long expiresAtMillis) {

    /** True when the token has at least {@code marginMillis} left. */
    public boolean validFor(long marginMillis) {
        return System.currentTimeMillis() + marginMillis < expiresAtMillis;
    }

    @Override
    public String toString() {
        return "MinecraftSession[" + profile.name() + ", token redacted]";
    }
}

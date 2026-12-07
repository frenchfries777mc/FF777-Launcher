package dev.ff777.launcher.auth;

/**
 * What the player needs to finish signing in on another device or in a browser: open {@link #verificationUri} and
 * type {@link #userCode}. {@link #deviceCode} is secret and stays inside the launcher.
 */
public record DeviceCode(String userCode, String verificationUri, long expiresAtMillis, int intervalSeconds, String deviceCode) {
    @Override
    public String toString() {
        return "DeviceCode[" + userCode + " at " + verificationUri + "]";
    }
}

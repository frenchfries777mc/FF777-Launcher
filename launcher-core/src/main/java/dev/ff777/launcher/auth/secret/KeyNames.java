package dev.ff777.launcher.auth.secret;

/** Keys become file names and command arguments, so only a safe alphabet is accepted. */
final class KeyNames {
    private KeyNames() {
    }

    static String check(String key) {
        if (key == null || !key.matches("[A-Za-z0-9._:-]{1,80}")) throw new IllegalArgumentException("Bad secret key");
        return key;
    }

    static String fileName(String key) {
        return check(key).replace(':', '_');
    }
}

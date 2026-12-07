package dev.ff777.launcher.app;

import dev.ff777.launcher.auth.AuthException;

import java.util.Locale;

/** What to tell the player for each sign-in failure. */
public final class AuthText {
    private AuthText() {
    }

    public static String explain(AuthException e) {
        String key = "auth.reason." + e.reason.name().toLowerCase(Locale.ROOT);
        return e.reason == AuthException.Reason.SERVICE_ERROR ? I18n.t(key, e.getMessage()) : I18n.t(key);
    }

    /** A web page that fixes the problem, or null. Opened only when the player clicks the button. */
    public static String helpUrl(AuthException.Reason reason) {
        return switch (reason) {
            case NO_XBOX_ACCOUNT, ADULT_VERIFICATION -> "https://www.xbox.com/";
            case CHILD_ACCOUNT -> "https://account.microsoft.com/family/";
            case NOT_OWNED -> "https://www.minecraft.net/";
            default -> null;
        };
    }
}

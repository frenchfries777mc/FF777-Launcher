package dev.ff777.launcher.auth;

import java.io.IOException;

/**
 * A sign-in step failed for a reason the player can usually act on. The launcher shows a message per
 * {@link Reason}; {@link #getMessage()} is English detail for logs and never contains a token.
 */
public final class AuthException extends IOException {

    public enum Reason {
        /** The player closed the sign-in window or pressed cancel. */
        CANCELLED,
        /** The device code was not entered in time. */
        CODE_EXPIRED,
        /** The player refused the permission request on the Microsoft page. */
        DECLINED,
        /** The saved sign-in is no longer valid (password changed, revoked, unused for a long time). */
        SIGN_IN_AGAIN,
        /** Minecraft services do not accept this launcher's app ID yet (review by Microsoft pending). */
        APP_NOT_APPROVED,
        /** The Microsoft account has no Xbox profile yet. */
        NO_XBOX_ACCOUNT,
        /** Xbox Live is not available in the account's country or region. */
        XBOX_UNAVAILABLE,
        /** South Korean accounts must complete adult (age) verification on Xbox first. */
        ADULT_VERIFICATION,
        /** A child account must be added to a Microsoft family group by an adult. */
        CHILD_ACCOUNT,
        /** The account does not own Minecraft: Java Edition, or has not created a profile name yet. */
        NOT_OWNED,
        /** Too many sign-in attempts; try again later. */
        RATE_LIMITED,
        /** Any other answer from Microsoft, Xbox or Minecraft services. */
        SERVICE_ERROR
    }

    public final Reason reason;

    public AuthException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public AuthException(Reason reason, String message, Throwable cause) {
        super(message, cause);
        this.reason = reason;
    }
}

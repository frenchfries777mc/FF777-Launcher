package dev.ff777.launcher.auth;

import com.google.gson.JsonObject;
import dev.ff777.launcher.util.Http;
import dev.ff777.launcher.version.Json;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;

/** OAuth 2.0 device authorization grant against the Microsoft identity platform (personal accounts). */
public final class MicrosoftAuth {
    private static final String FORM = "application/x-www-form-urlencoded";

    /** Microsoft tokens: the access token goes to Xbox, the refresh token is what the launcher keeps. */
    public record Tokens(String accessToken, String refreshToken) {
        @Override
        public String toString() {
            return "Tokens[redacted]";
        }
    }

    /** Waits between polls; tests replace it so they do not sleep. */
    public interface Sleeper {
        void sleep(long millis) throws InterruptedException;
    }

    private final Http http;
    private final AuthConfig config;
    private final String authority;
    private final Sleeper sleeper;

    public MicrosoftAuth(Http http, AuthConfig config, Endpoints endpoints, Sleeper sleeper) {
        this.http = http;
        this.config = config;
        this.authority = endpoints.microsoftAuthority();
        this.sleeper = sleeper;
    }

    public DeviceCode requestDeviceCode() throws IOException {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("client_id", config.clientId());
        fields.put("scope", config.scope());
        Http.Response response = http.send("POST", authority + "/oauth2/v2.0/devicecode", Map.of(), FORM, Http.form(fields));
        JsonObject body = object(response);
        if (!response.ok()) throw oauthError(body, response.status());
        int interval = (int) Math.max(1, Json.number(body, "interval", 5));
        long expiresIn = Json.number(body, "expires_in", 900);
        return new DeviceCode(Json.string(body, "user_code"), Json.string(body, "verification_uri"),
                System.currentTimeMillis() + expiresIn * 1000, interval, Json.string(body, "device_code"));
    }

    /** Polls until the player has entered the code, refused, or the code expired. */
    public Tokens awaitTokens(DeviceCode code, BooleanSupplier cancelled) throws IOException {
        long interval = code.intervalSeconds() * 1000L;
        while (true) {
            if (cancelled.getAsBoolean()) throw new AuthException(AuthException.Reason.CANCELLED, "Sign-in cancelled");
            if (System.currentTimeMillis() > code.expiresAtMillis()) {
                throw new AuthException(AuthException.Reason.CODE_EXPIRED, "The sign-in code expired");
            }
            Map<String, String> fields = new LinkedHashMap<>();
            fields.put("grant_type", "urn:ietf:params:oauth:grant-type:device_code");
            fields.put("client_id", config.clientId());
            fields.put("device_code", code.deviceCode());
            Http.Response response = http.send("POST", authority + "/oauth2/v2.0/token", Map.of(), FORM, Http.form(fields));
            JsonObject body = object(response);
            if (response.ok()) return tokens(body);
            String error = Json.string(body, "error");
            switch (error == null ? "" : error) {
                case "authorization_pending" -> { }
                case "slow_down" -> interval += 5000;
                case "authorization_declined" -> throw new AuthException(AuthException.Reason.DECLINED, "The permission request was declined");
                case "expired_token", "code_expired" -> throw new AuthException(AuthException.Reason.CODE_EXPIRED, "The sign-in code expired");
                default -> throw oauthError(body, response.status());
            }
            try {
                sleeper.sleep(interval);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AuthException(AuthException.Reason.CANCELLED, "Sign-in interrupted");
            }
        }
    }

    /** Exchanges a saved refresh token for new tokens. Microsoft may rotate the refresh token: save the new one. */
    public Tokens refresh(String refreshToken) throws IOException {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("grant_type", "refresh_token");
        fields.put("client_id", config.clientId());
        fields.put("refresh_token", refreshToken);
        fields.put("scope", config.scope());
        Http.Response response = http.send("POST", authority + "/oauth2/v2.0/token", Map.of(), FORM, Http.form(fields));
        JsonObject body = object(response);
        if (response.ok()) {
            Tokens tokens = tokens(body);
            return tokens.refreshToken() == null ? new Tokens(tokens.accessToken(), refreshToken) : tokens;
        }
        if ("invalid_grant".equals(Json.string(body, "error"))) {
            throw new AuthException(AuthException.Reason.SIGN_IN_AGAIN, "The saved Microsoft sign-in is no longer valid");
        }
        throw oauthError(body, response.status());
    }

    private static Tokens tokens(JsonObject body) throws AuthException {
        String access = Json.string(body, "access_token");
        if (access == null) throw new AuthException(AuthException.Reason.SERVICE_ERROR, "Microsoft returned no access token");
        return new Tokens(access, Json.string(body, "refresh_token"));
    }

    private static JsonObject object(Http.Response response) {
        try {
            return response.json().getAsJsonObject();
        } catch (IOException | RuntimeException e) {
            return new JsonObject();
        }
    }

    /** Keeps only the error code and the AADSTS number: descriptions can echo request details. */
    private static AuthException oauthError(JsonObject body, int status) {
        String error = Json.string(body, "error");
        String description = Json.string(body, "error_description");
        String aadsts = "";
        if (description != null) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("AADSTS\\d+").matcher(description);
            if (m.find()) aadsts = " " + m.group();
        }
        if (status == 429) return new AuthException(AuthException.Reason.RATE_LIMITED, "Microsoft sign-in is rate limited");
        return new AuthException(AuthException.Reason.SERVICE_ERROR,
                "Microsoft sign-in failed: " + (error == null ? "HTTP " + status : error) + aadsts);
    }
}

package dev.ff777.launcher.auth;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.ff777.launcher.util.Http;
import dev.ff777.launcher.version.Json;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

/**
 * Turns a Microsoft access token into a Minecraft session: Xbox Live user token, XSTS token for Minecraft
 * services, Minecraft access token, then the Java Edition profile (which also proves the account has the game).
 */
public final class MinecraftLogin {
    private static final String JSON = "application/json";

    /** Progress callback, so the UI can say which step is running. */
    public enum Step { XBOX, MINECRAFT, PROFILE }

    public interface StepListener {
        void step(Step step);
    }

    private final Http http;
    private final Endpoints endpoints;

    public MinecraftLogin(Http http, Endpoints endpoints) {
        this.http = http;
        this.endpoints = endpoints;
    }

    public MinecraftSession login(String microsoftAccessToken, StepListener listener) throws IOException {
        listener.step(Step.XBOX);
        JsonObject xbl = new JsonObject();
        JsonObject props = new JsonObject();
        props.addProperty("AuthMethod", "RPS");
        props.addProperty("SiteName", "user.auth.xboxlive.com");
        // "d=" marks a token from the Microsoft identity platform (an Azure app), as opposed to a Live SDK ticket.
        props.addProperty("RpsTicket", "d=" + microsoftAccessToken);
        xbl.add("Properties", props);
        xbl.addProperty("RelyingParty", "http://auth.xboxlive.com");
        xbl.addProperty("TokenType", "JWT");
        Http.Response userResponse = http.send("POST", endpoints.xboxUser() + "/user/authenticate",
                Map.of("x-xbl-contract-version", "1"), JSON, Json.GSON.toJson(xbl));
        if (!userResponse.ok()) throw xboxError(userResponse, "Xbox Live sign-in");
        String userToken = Json.string(object(userResponse), "Token");
        if (userToken == null) throw new AuthException(AuthException.Reason.SERVICE_ERROR, "Xbox Live returned no token");

        JsonObject xsts = new JsonObject();
        JsonObject xstsProps = new JsonObject();
        xstsProps.addProperty("SandboxId", "RETAIL");
        JsonArray userTokens = new JsonArray();
        userTokens.add(userToken);
        xstsProps.add("UserTokens", userTokens);
        xsts.add("Properties", xstsProps);
        xsts.addProperty("RelyingParty", "rp://api.minecraftservices.com/");
        xsts.addProperty("TokenType", "JWT");
        Http.Response xstsResponse = http.send("POST", endpoints.xsts() + "/xsts/authorize",
                Map.of("x-xbl-contract-version", "1"), JSON, Json.GSON.toJson(xsts));
        if (!xstsResponse.ok()) throw xboxError(xstsResponse, "Xbox security token");
        JsonObject xstsBody = object(xstsResponse);
        String xstsToken = Json.string(xstsBody, "Token");
        String userHash = userHash(xstsBody);
        if (xstsToken == null || userHash == null) throw new AuthException(AuthException.Reason.SERVICE_ERROR, "Xbox returned an incomplete token");

        listener.step(Step.MINECRAFT);
        JsonObject mc = new JsonObject();
        mc.addProperty("identityToken", "XBL3.0 x=" + userHash + ";" + xstsToken);
        Http.Response mcResponse = http.send("POST", endpoints.minecraft() + "/authentication/login_with_xbox",
                Map.of(), JSON, Json.GSON.toJson(mc));
        if (mcResponse.status() == 403) {
            // New app IDs are refused here until Microsoft approves them for Minecraft services.
            throw new AuthException(AuthException.Reason.APP_NOT_APPROVED,
                    "Minecraft services refused this launcher (app registration not approved yet)");
        }
        if (mcResponse.status() == 429) throw new AuthException(AuthException.Reason.RATE_LIMITED, "Minecraft sign-in is rate limited");
        if (!mcResponse.ok()) throw new AuthException(AuthException.Reason.SERVICE_ERROR, "Minecraft sign-in failed: HTTP " + mcResponse.status());
        JsonObject mcBody = object(mcResponse);
        String accessToken = Json.string(mcBody, "access_token");
        if (accessToken == null) throw new AuthException(AuthException.Reason.SERVICE_ERROR, "Minecraft returned no token");
        long expiresIn = Json.number(mcBody, "expires_in", 86400);

        listener.step(Step.PROFILE);
        MinecraftProfile profile = profile(accessToken);
        return new MinecraftSession(profile, accessToken, xuid(accessToken), System.currentTimeMillis() + expiresIn * 1000);
    }

    /** The profile only exists for accounts that own Java Edition (or have it through Game Pass) and chose a name. */
    public MinecraftProfile profile(String minecraftAccessToken) throws IOException {
        Http.Response response = http.send("GET", endpoints.minecraft() + "/minecraft/profile",
                Map.of("Authorization", "Bearer " + minecraftAccessToken), null, null);
        if (response.status() == 404) {
            throw new AuthException(AuthException.Reason.NOT_OWNED, "This account has no Minecraft: Java Edition profile");
        }
        if (response.status() == 429) throw new AuthException(AuthException.Reason.RATE_LIMITED, "Minecraft profile is rate limited");
        if (!response.ok()) throw new AuthException(AuthException.Reason.SERVICE_ERROR, "Minecraft profile failed: HTTP " + response.status());
        return parseProfile(object(response));
    }

    /**
     * Reads a profile answer ({@code /minecraft/profile}, and the skin upload and reset answers, which have the same
     * shape). Only an active skin on Mojang's texture server is kept.
     */
    public static MinecraftProfile parseProfile(JsonObject body) throws AuthException {
        String id = Json.string(body, "id");
        String name = Json.string(body, "name");
        if (id == null || name == null) throw new AuthException(AuthException.Reason.NOT_OWNED, "The Minecraft profile is incomplete");
        JsonObject skin = activeSkin(body);
        String variant = skin == null ? null : Json.string(skin, "variant");
        if (variant != null) {
            variant = variant.toLowerCase(java.util.Locale.ROOT);
            if (!variant.equals("classic") && !variant.equals("slim")) variant = null;
        }
        return new MinecraftProfile(parseUuid(id), name, skin == null ? null : Json.string(skin, "url"), variant);
    }

    private static JsonObject activeSkin(JsonObject profile) {
        JsonArray skins = Json.array(profile, "skins");
        if (skins == null) return null;
        for (JsonElement e : skins) {
            if (!e.isJsonObject()) continue;
            JsonObject skin = e.getAsJsonObject();
            if ("ACTIVE".equals(Json.string(skin, "state")) && isTextureUrl(Json.string(skin, "url"))) return skin;
        }
        return null;
    }

    /** Skins are only ever fetched from Mojang's texture server. */
    public static boolean isTextureUrl(String url) {
        if (url == null) return false;
        try {
            URI uri = URI.create(url);
            String scheme = uri.getScheme();
            return ("https".equals(scheme) || "http".equals(scheme)) && "textures.minecraft.net".equals(uri.getHost());
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    static UUID parseUuid(String id) throws AuthException {
        String hex = id.replace("-", "");
        if (!hex.matches("[0-9a-fA-F]{32}")) throw new AuthException(AuthException.Reason.SERVICE_ERROR, "Bad profile ID");
        return UUID.fromString(hex.replaceFirst("(.{8})(.{4})(.{4})(.{4})(.{12})", "$1-$2-$3-$4-$5"));
    }

    private static String userHash(JsonObject xsts) {
        JsonObject claims = Json.object(xsts, "DisplayClaims");
        JsonArray xui = claims == null ? null : Json.array(claims, "xui");
        if (xui == null || xui.isEmpty() || !xui.get(0).isJsonObject()) return null;
        return Json.string(xui.get(0).getAsJsonObject(), "uhs");
    }

    /** The Xbox user ID is a claim inside the Minecraft token (a JWT); the game sends it with telemetry. */
    static String xuid(String minecraftAccessToken) {
        String[] parts = minecraftAccessToken.split("\\.");
        if (parts.length < 2) return "0";
        try {
            String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
            JsonElement json = Json.parse(payload);
            String xuid = json.isJsonObject() ? Json.string(json.getAsJsonObject(), "xuid") : null;
            return xuid != null && xuid.matches("\\d{1,20}") ? xuid : "0";
        } catch (IOException | RuntimeException e) {
            return "0";
        }
    }

    /**
     * Xbox explains refusals with an XErr number. These are the documented ones a player can fix; the others
     * become {@link AuthException.Reason#SERVICE_ERROR}.
     */
    static AuthException xboxError(Http.Response response, String what) {
        long xerr = 0;
        try {
            JsonElement body = response.json();
            if (body.isJsonObject()) xerr = Json.number(body.getAsJsonObject(), "XErr", 0);
        } catch (IOException | RuntimeException ignored) {
            // Not JSON: fall through with no XErr.
        }
        if (response.status() == 429) return new AuthException(AuthException.Reason.RATE_LIMITED, what + " is rate limited");
        AuthException.Reason reason;
        if (xerr == 2148916233L) reason = AuthException.Reason.NO_XBOX_ACCOUNT;
        else if (xerr == 2148916235L) reason = AuthException.Reason.XBOX_UNAVAILABLE;
        else if (xerr == 2148916236L || xerr == 2148916237L) reason = AuthException.Reason.ADULT_VERIFICATION;
        else if (xerr == 2148916238L) reason = AuthException.Reason.CHILD_ACCOUNT;
        else reason = AuthException.Reason.SERVICE_ERROR;
        return new AuthException(reason, what + " failed: HTTP " + response.status() + (xerr != 0 ? ", XErr " + xerr : ""));
    }

    private static JsonObject object(Http.Response response) throws AuthException {
        try {
            JsonElement json = response.json();
            if (json.isJsonObject()) return json.getAsJsonObject();
        } catch (IOException | RuntimeException ignored) {
            // Reported below.
        }
        throw new AuthException(AuthException.Reason.SERVICE_ERROR, "Unexpected answer from a sign-in service");
    }
}

package dev.ff777.launcher.auth;

import com.google.gson.JsonElement;
import dev.ff777.launcher.util.Http;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Map;

/**
 * Changes the skin of a signed-in Java Edition profile through Minecraft services: upload a PNG (classic or slim
 * arms) or go back to the default skin. Needs a Minecraft access token, so it only works for Microsoft accounts.
 */
public final class SkinClient {
    /** Skins are 64×64 (or the old 64×32 layout); anything over this size is refused before sending. */
    public static final int MAX_BYTES = 256 * 1024;

    public enum Variant {
        CLASSIC, SLIM;

        public String wire() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private final Http http;
    private final Endpoints endpoints;

    public SkinClient(Http http, Endpoints endpoints) {
        this.http = http;
        this.endpoints = endpoints;
    }

    /** Uploads {@code png} as the active skin and returns the updated profile. */
    public MinecraftProfile upload(String minecraftAccessToken, byte[] png, Variant variant) throws IOException {
        checkSkin(png);
        String boundary = "----FF777" + Long.toHexString(new SecureRandom().nextLong()) + Long.toHexString(System.nanoTime());
        ByteArrayOutputStream body = new ByteArrayOutputStream(png.length + 512);
        part(body, boundary, "Content-Disposition: form-data; name=\"variant\"\r\n\r\n");
        body.writeBytes(variant.wire().getBytes(StandardCharsets.US_ASCII));
        body.writeBytes("\r\n".getBytes(StandardCharsets.US_ASCII));
        part(body, boundary, "Content-Disposition: form-data; name=\"file\"; filename=\"skin.png\"\r\nContent-Type: image/png\r\n\r\n");
        body.writeBytes(png);
        body.writeBytes(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.US_ASCII));
        Http.Response response = http.sendBytes("POST", endpoints.minecraft() + "/minecraft/profile/skins",
                Map.of("Authorization", "Bearer " + minecraftAccessToken), "multipart/form-data; boundary=" + boundary,
                body.toByteArray());
        return profileFrom(response, "Skin upload");
    }

    /** Removes the uploaded skin, so the profile shows a default skin again. */
    public MinecraftProfile reset(String minecraftAccessToken) throws IOException {
        Http.Response response = http.send("DELETE", endpoints.minecraft() + "/minecraft/profile/skins/active",
                Map.of("Authorization", "Bearer " + minecraftAccessToken), null, null);
        return profileFrom(response, "Skin reset");
    }

    private static void part(ByteArrayOutputStream body, String boundary, String headers) {
        body.writeBytes(("--" + boundary + "\r\n" + headers).getBytes(StandardCharsets.US_ASCII));
    }

    private static MinecraftProfile profileFrom(Http.Response response, String what) throws IOException {
        if (response.status() == 401) throw new AuthException(AuthException.Reason.SIGN_IN_AGAIN, what + ": sign-in expired");
        if (response.status() == 429) throw new AuthException(AuthException.Reason.RATE_LIMITED, what + " is rate limited");
        if (response.status() == 400) throw new SkinException(what + " refused: the image is not a valid skin");
        if (!response.ok()) throw new AuthException(AuthException.Reason.SERVICE_ERROR, what + " failed: HTTP " + response.status());
        JsonElement json;
        try {
            json = response.json();
        } catch (IOException | RuntimeException e) {
            throw new AuthException(AuthException.Reason.SERVICE_ERROR, what + ": unexpected answer");
        }
        if (!json.isJsonObject()) throw new AuthException(AuthException.Reason.SERVICE_ERROR, what + ": unexpected answer");
        return MinecraftLogin.parseProfile(json.getAsJsonObject());
    }

    /** The file is not something Minecraft accepts as a skin. */
    public static final class SkinException extends IOException {
        public SkinException(String message) {
            super(message);
        }
    }

    /** Checks the PNG signature and size: 64 wide, 64 or 32 high (read from the IHDR chunk; no image decoding). */
    public static void checkSkin(byte[] png) throws SkinException {
        if (png == null || png.length < 33) throw new SkinException("Not a PNG file");
        if (png.length > MAX_BYTES) throw new SkinException("The skin file is too large");
        byte[] sig = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
        for (int i = 0; i < sig.length; i++) if (png[i] != sig[i]) throw new SkinException("Not a PNG file");
        if (png[12] != 'I' || png[13] != 'H' || png[14] != 'D' || png[15] != 'R') throw new SkinException("Not a PNG file");
        int width = readInt(png, 16);
        int height = readInt(png, 20);
        if (width != 64 || (height != 64 && height != 32)) {
            throw new SkinException("A skin must be 64×64 or 64×32 pixels (this one is " + width + "×" + height + ")");
        }
    }

    private static int readInt(byte[] b, int at) {
        return ((b[at] & 0xFF) << 24) | ((b[at + 1] & 0xFF) << 16) | ((b[at + 2] & 0xFF) << 8) | (b[at + 3] & 0xFF);
    }
}

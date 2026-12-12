package dev.ff777.launcher.logs;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.ff777.launcher.util.Http;
import dev.ff777.launcher.version.Json;

import java.io.IOException;
import java.net.URI;
import java.util.Map;

/**
 * Shares a game log on mclo.gs, a free paste service for Minecraft logs, so the player can send a link when asking for
 * help. Only runs when the player presses the upload button and confirms; the text is redacted again here, whatever
 * the caller did, and the answer is only trusted when it is an {@code https://mclo.gs/} page.
 */
public final class LogUpload {
    public static final String SERVICE_HOST = "mclo.gs";
    static final String OFFICIAL_API = "https://api.mclo.gs";
    /** mclo.gs keeps at most 25,000 lines and 10 MiB; the end of a log is where errors are, so the start is cut. */
    static final int MAX_LINES = 25_000;
    static final int MAX_CHARS = 10 * 1024 * 1024 - 1024;

    private final Http http;
    private final String api;

    public LogUpload(Http http) {
        this(http, OFFICIAL_API);
    }

    LogUpload(Http http, String api) {
        this.http = http;
        this.api = api;
    }

    /** Thrown when mclo.gs refuses the log or answers with something that is not a link to it. */
    public static final class UploadException extends IOException {
        public UploadException(String message) {
            super(message);
        }
    }

    /** Uploads the redacted log and returns the page address, e.g. {@code https://mclo.gs/AbCdEf1}. */
    public String upload(String log, LogRedactor redactor) throws IOException {
        String text = limit(redactor.redact(log == null ? "" : log));
        if (text.isBlank()) throw new UploadException("The log is empty");
        Http.Response response = http.send("POST", api + "/1/log", Map.of(), "application/x-www-form-urlencoded",
                Http.form(Map.of("content", text)));
        JsonObject body = null;
        try {
            JsonElement json = response.json();
            if (json.isJsonObject()) body = json.getAsJsonObject();
        } catch (IOException | RuntimeException ignored) {
            // Reported below.
        }
        if (body == null) throw new UploadException("mclo.gs answered HTTP " + response.status());
        if (!response.ok() || !body.has("success") || !body.get("success").getAsBoolean()) {
            String error = Json.string(body, "error");
            throw new UploadException("mclo.gs refused the log" + (error == null ? "" : ": " + shorten(error)));
        }
        String url = Json.string(body, "url");
        if (!isServicePage(url)) throw new UploadException("mclo.gs answered with an unexpected address");
        return url;
    }

    /** True only for {@code https://mclo.gs/<id>}: no other host, port, user part, query or path depth. */
    public static boolean isServicePage(String url) {
        if (url == null) return false;
        try {
            URI uri = URI.create(url);
            return "https".equals(uri.getScheme()) && SERVICE_HOST.equals(uri.getHost()) && uri.getPort() == -1
                    && uri.getUserInfo() == null && uri.getQuery() == null && uri.getFragment() == null
                    && uri.getPath() != null && uri.getPath().matches("/[A-Za-z0-9]{3,32}");
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** Keeps the last {@link #MAX_LINES} lines and at most {@link #MAX_CHARS} characters. */
    static String limit(String text) {
        String[] lines = text.split("\n", -1);
        String s = text;
        if (lines.length > MAX_LINES) {
            s = String.join("\n", java.util.Arrays.copyOfRange(lines, lines.length - MAX_LINES, lines.length));
        }
        if (s.length() > MAX_CHARS) {
            s = s.substring(s.length() - MAX_CHARS);
            int nl = s.indexOf('\n');
            if (nl >= 0 && nl < 4096) s = s.substring(nl + 1);
        }
        return s;
    }

    private static String shorten(String s) {
        String t = s.replaceAll("\\s+", " ").strip();
        return t.length() > 120 ? t.substring(0, 120) : t;
    }
}

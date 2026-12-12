package dev.ff777.launcher.util;

import com.google.gson.JsonElement;
import dev.ff777.launcher.version.Json;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.ProxySelector;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;

/** Small HTTP client with retries, a User-Agent, checksum verification and atomic file writes. */
public final class Http {
    private static final int ATTEMPTS = 4;

    private final HttpClient client;
    private final String userAgent;

    public Http(String userAgent) {
        this.userAgent = userAgent;
        this.client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(20))
                .proxy(ProxySelector.getDefault())
                .build();
    }

    /** Thrown for HTTP status codes that retrying will not fix (4xx other than 408/429). */
    public static final class StatusException extends IOException {
        public final int status;

        StatusException(int status, String url) {
            super("HTTP " + status + " for " + url);
            this.status = status;
        }
    }

    public String getString(String url) throws IOException {
        return withRetries(url, () -> {
            HttpResponse<String> response = client.send(request(url), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            check(response.statusCode(), url);
            return response.body();
        });
    }

    public JsonElement getJson(String url) throws IOException {
        return Json.parse(getString(url));
    }

    /**
     * Downloads to a temporary file next to {@code target}, verifies it, then moves it into place, so a crash or a
     * bad download never leaves a broken file under the real name.
     */
    public void download(String url, Path target, Hashing.Checksum checksum, long expectedSize) throws IOException {
        Files.createDirectories(target.toAbsolutePath().getParent());
        withRetries(url, () -> {
            Path temp = target.resolveSibling(target.getFileName() + ".part");
            try {
                HttpResponse<Path> response = client.send(request(url), HttpResponse.BodyHandlers.ofFile(temp));
                check(response.statusCode(), url);
                if (expectedSize >= 0 && Files.size(temp) != expectedSize) {
                    throw new IOException("Size mismatch for " + url + ": expected " + expectedSize + ", got " + Files.size(temp));
                }
                if (checksum != null && !checksum.matches(temp)) {
                    throw new IOException(checksum.algorithm() + " mismatch for " + url);
                }
                try {
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (IOException e) {
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
                }
                return null;
            } finally {
                Files.deleteIfExists(temp);
            }
        });
    }

    /** Status and body of a request whose error responses the caller wants to read (sign-in services). */
    public record Response(int status, String body) {
        public boolean ok() {
            return status >= 200 && status < 300;
        }

        public JsonElement json() throws IOException {
            return Json.parse(body);
        }
    }

    /**
     * Sends a request and returns any status without throwing for it; only network failures are retried. Bodies
     * may contain tokens, so neither the request nor the response is ever logged here.
     */
    public Response send(String method, String url, Map<String, String> headers, String contentType, String body)
            throws IOException {
        return withRetries(url, () -> {
            HttpRequest.Builder builder = builder(url).header("Accept", "application/json");
            headers.forEach(builder::header);
            if (body != null) {
                builder.header("Content-Type", contentType);
                builder.method(method, HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
            } else {
                builder.method(method, HttpRequest.BodyPublishers.noBody());
            }
            HttpResponse<String> response = client.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() >= 500 || response.statusCode() == 408) {
                throw new IOException("HTTP " + response.statusCode() + " for " + url);
            }
            return new Response(response.statusCode(), response.body());
        });
    }

    /**
     * Like {@link #send} but with a binary body (multipart uploads). Bodies may contain tokens or files, so nothing is
     * logged here either.
     */
    public Response sendBytes(String method, String url, Map<String, String> headers, String contentType, byte[] body)
            throws IOException {
        return withRetries(url, () -> {
            HttpRequest.Builder builder = builder(url).header("Accept", "application/json");
            headers.forEach(builder::header);
            builder.header("Content-Type", contentType);
            builder.method(method, HttpRequest.BodyPublishers.ofByteArray(body));
            HttpResponse<String> response = client.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() >= 500 || response.statusCode() == 408) {
                throw new IOException("HTTP " + response.statusCode() + " for " + url);
            }
            return new Response(response.statusCode(), response.body());
        });
    }

    /** Form-encodes the fields ({@code application/x-www-form-urlencoded}). */
    public static String form(Map<String, String> fields) {
        StringBuilder out = new StringBuilder();
        fields.forEach((k, v) -> {
            if (!out.isEmpty()) out.append('&');
            out.append(URLEncoder.encode(k, StandardCharsets.UTF_8)).append('=').append(URLEncoder.encode(v, StandardCharsets.UTF_8));
        });
        return out.toString();
    }

    private HttpRequest request(String url) throws IOException {
        return builder(url).GET().build();
    }

    private HttpRequest.Builder builder(String url) throws IOException {
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException e) {
            throw new IOException("Bad URL: " + url, e);
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("https") && !scheme.equals("http")) throw new IOException("Unsupported URL: " + url);
        return HttpRequest.newBuilder(uri)
                .timeout(Duration.ofMinutes(2))
                .header("User-Agent", userAgent);
    }

    private static void check(int status, String url) throws IOException {
        if (status >= 200 && status < 300) return;
        if (status >= 400 && status < 500 && status != 408 && status != 429) throw new StatusException(status, url);
        throw new IOException("HTTP " + status + " for " + url);
    }

    private interface Call<T> {
        T run() throws IOException, InterruptedException;
    }

    private static <T> T withRetries(String url, Call<T> call) throws IOException {
        IOException last = null;
        for (int attempt = 1; attempt <= ATTEMPTS; attempt++) {
            try {
                return call.run();
            } catch (StatusException e) {
                throw e;
            } catch (IOException e) {
                last = e;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new InterruptedIOException("Interrupted while fetching " + url);
            }
            if (attempt < ATTEMPTS) {
                try {
                    Thread.sleep(500L * (1L << attempt));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new InterruptedIOException("Interrupted while fetching " + url);
                }
            }
        }
        throw last;
    }
}

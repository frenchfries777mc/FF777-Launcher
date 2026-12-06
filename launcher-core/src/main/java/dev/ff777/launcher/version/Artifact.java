package dev.ff777.launcher.version;

/**
 * One file to fetch: a repository-relative path, where to download it, and what it must hash to.
 *
 * @param url  empty when the file has no download location (it must already be present)
 * @param sha1 null when the source publishes no checksum (e.g. some loader profiles)
 * @param size -1 when unknown
 */
public record Artifact(String path, String url, String sha1, long size) {
    public boolean downloadable() {
        return url != null && !url.isEmpty();
    }
}

package dev.ff777.launcher.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;

public final class Hashing {
    private Hashing() {
    }

    /** An expected digest. {@code algorithm} is a {@link MessageDigest} name such as SHA-1 or SHA-512. */
    public record Checksum(String algorithm, String hex) {
        public Checksum {
            hex = hex.toLowerCase(Locale.ROOT);
        }

        public static Checksum sha1(String hex) {
            return hex == null || hex.isEmpty() ? null : new Checksum("SHA-1", hex);
        }

        public static Checksum sha512(String hex) {
            return hex == null || hex.isEmpty() ? null : new Checksum("SHA-512", hex);
        }

        public boolean matches(Path file) throws IOException {
            return hex.equals(Hashing.hex(file, algorithm));
        }
    }

    /** SHA-1 of some bytes as lowercase hex (for cache file names, not for security). */
    public static String sha1Hex(byte[] data) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-1").digest(data));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String hex(Path file, String algorithm) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance(algorithm);
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
        byte[] buffer = new byte[64 * 1024];
        try (InputStream in = Files.newInputStream(file)) {
            int n;
            while ((n = in.read(buffer)) > 0) digest.update(buffer, 0, n);
        }
        return HexFormat.of().formatHex(digest.digest());
    }
}

package dev.ff777.launcher.update;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/**
 * The public half of the release signing key (Ed25519), shipped inside the launcher. Release archives are signed
 * with the private half, which only the maintainer keeps (see docs/RELEASING.md); it is never in this repository.
 * Without a public key in the build, the launcher only reports new versions and installs nothing.
 */
public final class UpdateKey {
    static final String RESOURCE = "/dev/ff777/launcher/update-key.pub";

    private final PublicKey key;

    private UpdateKey(PublicKey key) {
        this.key = key;
    }

    /** The key built into this launcher, or null if this build has none. */
    public static UpdateKey builtIn() {
        try (InputStream in = UpdateKey.class.getResourceAsStream(RESOURCE)) {
            if (in == null) return null;
            return parse(new String(in.readAllBytes(), StandardCharsets.US_ASCII));
        } catch (IOException | GeneralSecurityException | IllegalArgumentException e) {
            return null;
        }
    }

    /** Reads a base64 X.509 Ed25519 public key; lines starting with '#' are comments. */
    public static UpdateKey parse(String text) throws GeneralSecurityException {
        StringBuilder b64 = new StringBuilder();
        for (String line : text.split("\\R")) {
            String l = line.trim();
            if (!l.isEmpty() && !l.startsWith("#")) b64.append(l);
        }
        byte[] der = Base64.getDecoder().decode(b64.toString());
        return new UpdateKey(KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(der)));
    }

    /** True when {@code signatureFile} (base64) is a valid signature of {@code file}'s bytes. */
    public boolean verify(Path file, Path signatureFile) throws IOException {
        byte[] sig;
        try {
            sig = Base64.getDecoder().decode(Files.readString(signatureFile, StandardCharsets.US_ASCII).trim());
        } catch (IllegalArgumentException e) {
            return false;
        }
        try (InputStream in = Files.newInputStream(file)) {
            Signature verifier = Signature.getInstance("Ed25519");
            verifier.initVerify(key);
            byte[] buffer = new byte[65536];
            int n;
            while ((n = in.read(buffer)) > 0) verifier.update(buffer, 0, n);
            return verifier.verify(sig);
        } catch (GeneralSecurityException e) {
            return false;
        }
    }
}

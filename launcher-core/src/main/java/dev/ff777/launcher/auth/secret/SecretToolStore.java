package dev.ff777.launcher.auth.secret;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * Linux desktop keyring (GNOME Keyring, KWallet and others that speak the Secret Service API) through the
 * {@code secret-tool} command from libsecret. The secret goes through standard input, never the command line.
 */
public final class SecretToolStore implements SecretStore {
    static final String ID = "secret-service";
    private static final String APP = "ff777-launcher";
    // Unlocking the keyring can show a password prompt; give the player time to answer it.
    private static final long TIMEOUT_SECONDS = 120;

    private final String command;

    private SecretToolStore(String command) {
        this.command = command;
    }

    /** Null when {@code secret-tool} is missing or no keyring service answers. */
    public static SecretToolStore ifAvailable() {
        String path = findOnPath("secret-tool");
        if (path == null) return null;
        SecretToolStore store = new SecretToolStore(path);
        try {
            // A lookup of a key that does not exist exits 1 with no output when the service works; without a
            // service secret-tool prints an error instead.
            Result r = store.run(List.of("lookup", "application", APP, "key", "ff777-probe"), null, 15);
            return r.stderr.isBlank() && (r.exit == 0 || r.exit == 1) ? store : null;
        } catch (IOException e) {
            return null;
        }
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public boolean secure() {
        return true;
    }

    @Override
    public Optional<String> get(String key) throws IOException {
        Result r = run(List.of("lookup", "application", APP, "key", KeyNames.check(key)), null, TIMEOUT_SECONDS);
        if (r.exit == 0 && !r.stdout.isEmpty()) return Optional.of(r.stdout.strip());
        if (r.exit == 1 && r.stderr.isBlank()) return Optional.empty();
        throw new IOException("The keyring could not be read (secret-tool exit " + r.exit + ")");
    }

    @Override
    public void put(String key, String secret) throws IOException {
        Result r = run(List.of("store", "--label=FF777 Launcher (" + KeyNames.check(key) + ")", "application", APP, "key", key),
                secret, TIMEOUT_SECONDS);
        if (r.exit != 0) throw new IOException("The keyring refused to save the sign-in (secret-tool exit " + r.exit + ")");
    }

    @Override
    public void delete(String key) throws IOException {
        Result r = run(List.of("clear", "application", APP, "key", KeyNames.check(key)), null, TIMEOUT_SECONDS);
        if (r.exit != 0 && !(r.exit == 1 && r.stderr.isBlank())) {
            throw new IOException("The keyring could not remove the sign-in (secret-tool exit " + r.exit + ")");
        }
    }

    private record Result(int exit, String stdout, String stderr) {
    }

    private Result run(List<String> args, String stdin, long timeoutSeconds) throws IOException {
        List<String> cmd = new ArrayList<>();
        cmd.add(command);
        cmd.addAll(args);
        Process p = new ProcessBuilder(cmd).start();
        try (OutputStream in = p.getOutputStream()) {
            if (stdin != null) in.write(stdin.getBytes(StandardCharsets.UTF_8));
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        Thread outReader = pump(p.getInputStream(), out);
        Thread errReader = pump(p.getErrorStream(), err);
        try {
            if (!p.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                throw new IOException("The keyring did not answer in time");
            }
            outReader.join(2000);
            errReader.join(2000);
        } catch (InterruptedException e) {
            p.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while using the keyring");
        }
        return new Result(p.exitValue(), out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    private static Thread pump(InputStream in, ByteArrayOutputStream out) {
        Thread t = new Thread(() -> {
            try (in) {
                in.transferTo(out);
            } catch (IOException ignored) {
                // The process ended.
            }
        }, "secret-tool-io");
        t.setDaemon(true);
        t.start();
        return t;
    }

    private static String findOnPath(String name) {
        String path = System.getenv("PATH");
        if (path == null) return null;
        for (String dir : path.split(java.io.File.pathSeparator)) {
            if (dir.isEmpty()) continue;
            Path candidate = Path.of(dir, name);
            if (Files.isExecutable(candidate)) return candidate.toString();
        }
        return null;
    }
}

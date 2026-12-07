package dev.ff777.launcher.launch;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** A ready-to-run game command. {@link #toString()} hides the access token so commands can be logged safely. */
public record LaunchCommand(List<String> command, Path workingDir, String secret) {
    public LaunchCommand {
        command = List.copyOf(command);
    }

    public List<String> redacted() {
        List<String> out = new ArrayList<>(command.size());
        for (String arg : command) {
            out.add(secret != null && secret.length() > 1 && arg.contains(secret) ? arg.replace(secret, "<hidden>") : arg);
        }
        return out;
    }

    /**
     * Hides the access token in a line of game output: Minecraft 1.7 and older print the session ID, and players
     * copy logs into bug reports.
     */
    public String mask(String line) {
        return secret != null && secret.length() > 8 && line.contains(secret) ? line.replace(secret, "<hidden>") : line;
    }

    @Override
    public String toString() {
        return String.join(" ", redacted());
    }
}

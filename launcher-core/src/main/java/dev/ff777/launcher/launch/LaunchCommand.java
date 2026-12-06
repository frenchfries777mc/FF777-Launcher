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

    @Override
    public String toString() {
        return String.join(" ", redacted());
    }
}

package dev.ff777.launcher.launch;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

/** Starts the game and streams its (formatted) output to a consumer. */
public final class GameProcess {
    private final Process process;
    private final Thread reader;

    private GameProcess(Process process, Thread reader) {
        this.process = process;
        this.reader = reader;
    }

    public static GameProcess start(LaunchCommand command, Consumer<String> output) throws IOException {
        ProcessBuilder builder = new ProcessBuilder(command.command());
        builder.directory(command.workingDir().toFile());
        builder.redirectErrorStream(true);
        builder.redirectInput(ProcessBuilder.Redirect.INHERIT);
        Process process = builder.start();
        Thread reader = new Thread(() -> {
            GameLogFormatter formatter = new GameLogFormatter();
            try (BufferedReader in = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = in.readLine()) != null) {
                    for (String formatted : formatter.accept(line)) output.accept(command.mask(formatted));
                }
            } catch (IOException ignored) {
                // Process ended.
            }
        }, "ff777-game-output");
        reader.setDaemon(true);
        reader.start();
        return new GameProcess(process, reader);
    }

    public int waitFor() throws InterruptedException {
        int code = process.waitFor();
        reader.join(2000);
        return code;
    }

    public void stop() {
        process.destroy();
    }

    public long pid() {
        return process.pid();
    }
}

package dev.ff777.launcher.crash;

import java.nio.file.Path;
import java.util.List;

/** What the crash helper found out about one game that stopped with an error. */
public record CrashReport(List<Finding> findings, Path crashReport, Path nativeCrashLog, Path log, int exitCode) {
    public enum Kind {
        /** A mod needs another mod that is not installed. */
        MISSING_DEPENDENCY,
        /** Two mods cannot run together, or a mod needs a different version of another mod. */
        INCOMPATIBLE_MODS,
        /** A mod is made for another Minecraft version. */
        WRONG_MINECRAFT_VERSION,
        /** A mod needs a newer Java than the game runs on. */
        JAVA_VERSION,
        /** The same mod is installed twice. */
        DUPLICATE_MOD,
        /** A mod failed to change the game's code while it loaded. */
        MIXIN_FAILURE,
        /** The error happened inside a mod's code. */
        MOD_ERROR,
        OUT_OF_MEMORY,
        /** The graphics driver failed or does not support what the game needs. */
        GRAPHICS_DRIVER,
        /** The shader pack failed. */
        SHADER_ERROR,
        /** A game library file is missing or broken. */
        BROKEN_FILES,
        UNKNOWN
    }

    /** A mod involved in the crash; {@code fileName} is null when no installed jar matched. */
    public record Mod(String id, String name, String fileName) {
    }

    public enum ActionType {
        /** Disable {@code target} (a mod file name). */
        DISABLE_MOD,
        /** Install the Modrinth project {@code target}. */
        INSTALL_MOD,
        /** Look for newer versions of the instance's mods. */
        UPDATE_MODS,
        DISABLE_SHADERS,
        /** Raise the memory limit to {@code target} MiB. */
        MORE_MEMORY,
        /** Install the instance again to restore its files. */
        REPAIR,
        /** Open the driver download page {@code target}. */
        DRIVER_PAGE,
        /** Apply the low performance preset. */
        LOW_PRESET
    }

    public record Action(ActionType type, String target) {
    }

    /** One cause, the mods involved, the log line it was read from, and what can be done about it. */
    public record Finding(Kind kind, List<Mod> mods, String evidence, List<Action> actions) {
    }

    public boolean hasFindings() {
        return !findings.isEmpty() && findings.get(0).kind() != Kind.UNKNOWN;
    }
}

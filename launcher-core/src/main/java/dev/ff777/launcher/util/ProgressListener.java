package dev.ff777.launcher.util;

/** Progress callbacks for long operations. Called from worker threads; implementations must be thread-safe. */
public interface ProgressListener {
    ProgressListener NONE = new ProgressListener() {
    };

    /** A new step starts, e.g. "Downloading assets". */
    default void stage(String name) {
    }

    /** Items done out of total within the current step. */
    default void progress(long done, long total) {
    }

    /** Something the user should know, e.g. a mod that does not exist for this version. */
    default void warn(String message) {
    }

    default void info(String message) {
    }
}

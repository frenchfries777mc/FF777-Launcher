package dev.ff777.launcher.launch;

import java.util.ArrayList;
import java.util.List;

/** Per-launch choices that are not stored in the instance. */
public final class LaunchOptions {
    /** {@code host} or {@code host:port} to join right after start, or null. */
    public String server;
    public Integer width;
    public Integer height;
    /** Overrides the instance memory for this launch, in MiB. */
    public Integer memoryMb;
    public final List<String> extraJvmArgs = new ArrayList<>();
    public final List<String> extraGameArgs = new ArrayList<>();
}

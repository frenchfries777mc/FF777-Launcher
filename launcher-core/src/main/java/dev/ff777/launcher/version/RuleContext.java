package dev.ff777.launcher.version;

import dev.ff777.launcher.util.OsInfo;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** What a rule in a version file is checked against: the machine and the enabled launcher features. */
public final class RuleContext {
    public final OsInfo os;
    private final Set<String> features;

    public RuleContext(OsInfo os, Set<String> features) {
        this.os = os;
        this.features = features == null ? Collections.<String>emptySet() : new HashSet<>(features);
    }

    public static RuleContext of(OsInfo os) {
        return new RuleContext(os, null);
    }

    public boolean feature(String name) {
        return features.contains(name);
    }
}

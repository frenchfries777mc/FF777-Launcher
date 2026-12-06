package dev.ff777.launcher.version;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.List;

/**
 * A version with its {@code inheritsFrom} chain merged (e.g. a Fabric profile on top of vanilla 26.3), with
 * libraries already filtered by the rules for this machine and de-duplicated.
 */
public final class ResolvedVersion {
    /** Id of the version that was asked for, e.g. {@code fabric-loader-0.20.1-26.3}. */
    public final String id;
    /** Id of the vanilla version at the bottom of the chain, which owns the client jar, e.g. {@code 26.3}. */
    public final String rootId;
    public final String type;
    public final String mainClass;
    public final List<Library> libraries;
    /** Modern {@code arguments.jvm} entries from the whole chain, root first. Empty for old versions. */
    public final List<JsonElement> jvmArguments;
    /** Modern {@code arguments.game} entries from the whole chain, root first. */
    public final List<JsonElement> gameArguments;
    /** Pre-1.13 {@code minecraftArguments}, or null for modern versions. */
    public final String legacyGameArguments;
    /** {@code arguments.default-user-jvm} (memory and GC defaults the official launcher uses), may be empty. */
    public final List<JsonElement> defaultUserJvm;
    public final JsonObject assetIndex;
    public final String assets;
    /** {@code javaVersion}, or null when the file has none. */
    public final JsonObject javaVersion;
    /** {@code logging.client}, or null. */
    public final JsonObject logging;
    /** {@code downloads.client} of the root version. */
    public final JsonObject clientDownload;

    public ResolvedVersion(String id, String rootId, String type, String mainClass, List<Library> libraries,
                           List<JsonElement> jvmArguments, List<JsonElement> gameArguments, String legacyGameArguments,
                           List<JsonElement> defaultUserJvm, JsonObject assetIndex, String assets,
                           JsonObject javaVersion, JsonObject logging, JsonObject clientDownload) {
        this.id = id;
        this.rootId = rootId;
        this.type = type;
        this.mainClass = mainClass;
        this.libraries = List.copyOf(libraries);
        this.jvmArguments = List.copyOf(jvmArguments);
        this.gameArguments = List.copyOf(gameArguments);
        this.legacyGameArguments = legacyGameArguments;
        this.defaultUserJvm = List.copyOf(defaultUserJvm);
        this.assetIndex = assetIndex;
        this.assets = assets;
        this.javaVersion = javaVersion;
        this.logging = logging;
        this.clientDownload = clientDownload;
    }

    public boolean modernArguments() {
        return legacyGameArguments == null;
    }

    /** Mojang runtime component, e.g. {@code java-runtime-epsilon}; {@code jre-legacy} when the file says nothing. */
    public String javaComponent() {
        String component = Json.string(javaVersion, "component");
        return component != null ? component : "jre-legacy";
    }

    public int javaMajorVersion() {
        return (int) Json.number(javaVersion, "majorVersion", 8);
    }
}

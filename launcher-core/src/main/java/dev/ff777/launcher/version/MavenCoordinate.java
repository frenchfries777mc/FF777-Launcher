package dev.ff777.launcher.version;

/** {@code group:artifact:version[:classifier][@extension]}, as used in the {@code name} of version file libraries. */
public final class MavenCoordinate {
    public final String group;
    public final String artifact;
    public final String version;
    public final String classifier;
    public final String extension;

    public MavenCoordinate(String group, String artifact, String version, String classifier, String extension) {
        this.group = group;
        this.artifact = artifact;
        this.version = version;
        this.classifier = classifier;
        this.extension = extension == null ? "jar" : extension;
    }

    public static MavenCoordinate parse(String name) {
        if (name == null) throw new IllegalArgumentException("Library without name");
        String extension = "jar";
        int at = name.indexOf('@');
        if (at >= 0) {
            extension = name.substring(at + 1);
            name = name.substring(0, at);
        }
        String[] parts = name.split(":");
        if (parts.length < 3 || parts.length > 4) throw new IllegalArgumentException("Bad library name: " + name);
        for (String part : parts) {
            if (part.isEmpty() || part.contains("/") || part.contains("\\") || part.equals("..")) {
                throw new IllegalArgumentException("Bad library name: " + name);
            }
        }
        return new MavenCoordinate(parts[0], parts[1], parts[2], parts.length == 4 ? parts[3] : null, extension);
    }

    public MavenCoordinate withClassifier(String newClassifier) {
        return new MavenCoordinate(group, artifact, version, newClassifier, extension);
    }

    /** Relative path inside a Maven repository, always with forward slashes. */
    public String path() {
        return group.replace('.', '/') + "/" + artifact + "/" + version + "/" + artifact + "-" + version
                + (classifier != null ? "-" + classifier : "") + "." + extension;
    }

    /** Identity used to drop duplicate libraries: the version is left out on purpose. */
    public String key() {
        return group + ":" + artifact + (classifier != null ? ":" + classifier : "");
    }

    @Override
    public String toString() {
        return group + ":" + artifact + ":" + version + (classifier != null ? ":" + classifier : "");
    }
}

package dev.ff777.launcher.util;

import java.util.Locale;

/** The operating system as Mojang's version files and runtime manifests name it. */
public final class OsInfo {
    public enum Family {
        WINDOWS("windows"), LINUX("linux"), OSX("osx"), OTHER("unknown");

        public final String mojangName;

        Family(String mojangName) {
            this.mojangName = mojangName;
        }
    }

    public final Family family;
    /** Raw {@code os.arch}, e.g. amd64, x86_64, aarch64, x86. */
    public final String arch;
    /** Raw {@code os.version}. */
    public final String version;

    public OsInfo(Family family, String arch, String version) {
        this.family = family;
        this.arch = arch == null ? "" : arch.toLowerCase(Locale.ROOT);
        this.version = version == null ? "" : version;
    }

    public static OsInfo current() {
        String name = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        Family family;
        if (name.startsWith("windows")) family = Family.WINDOWS;
        else if (name.startsWith("mac") || name.startsWith("darwin")) family = Family.OSX;
        else if (name.contains("linux")) family = Family.LINUX;
        else family = Family.OTHER;
        return new OsInfo(family, System.getProperty("os.arch"), System.getProperty("os.version"));
    }

    public boolean isArm64() {
        return arch.equals("aarch64") || arch.equals("arm64");
    }

    /** 32-bit x86, which is what the {@code "arch": "x86"} rule in version files means. */
    public boolean isX86() {
        return arch.equals("x86") || arch.equals("i386") || arch.equals("i486") || arch.equals("i586") || arch.equals("i686");
    }

    public String bits() {
        return arch.contains("64") ? "64" : "32";
    }

    public String classpathSeparator() {
        return family == Family.WINDOWS ? ";" : ":";
    }

    /** Key of Mojang's Java runtime manifest for this machine, or null when Mojang ships no runtime for it. */
    public String runtimePlatform() {
        switch (family) {
            case WINDOWS:
                if (isArm64()) return "windows-arm64";
                return isX86() ? "windows-x86" : "windows-x64";
            case LINUX:
                if (isX86()) return "linux-i386";
                return isArm64() ? null : "linux";
            case OSX:
                return isArm64() ? "mac-os-arm64" : "mac-os";
            default:
                return null;
        }
    }

    @Override
    public String toString() {
        return family.mojangName + " " + version + " (" + arch + ")";
    }
}

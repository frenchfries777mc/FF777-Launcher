package dev.ff777.launcher.mods;

import dev.ff777.launcher.instance.Instance;
import dev.ff777.launcher.instance.InstanceStore;
import dev.ff777.launcher.perf.OptionsFile;
import dev.ff777.launcher.perf.PresetApplier;
import dev.ff777.launcher.util.Downloader;
import dev.ff777.launcher.util.GameVersions;
import dev.ff777.launcher.util.Hashing;
import dev.ff777.launcher.util.ProgressListener;
import dev.ff777.launcher.util.SafePaths;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Mods, shader packs and resource packs of one instance: what is there, turning them on and off, removing them,
 * and installing or updating them from Modrinth. Nothing is mirrored or bundled; every file comes from Modrinth's
 * CDN and is checked against Modrinth's hash.
 */
public final class ContentManager {
    /** Why a kind of content cannot be used with an instance. */
    public enum Unsupported {
        /** Mods need a mod loader; the instance is plain Minecraft. */
        NO_LOADER,
        /** Shader packs need Iris, which exists for Fabric on Minecraft 1.16.5 and newer. */
        NO_SHADER_LOADER
    }

    /**
     * One file or folder. {@code fileName} is always the enabled name; a disabled mod has {@code .disabled} added on
     * disk. {@code active} means: a mod is enabled, the shader pack is the one in use, the resource pack is turned on.
     */
    public record Entry(String fileName, boolean directory, boolean active, long size, String title, String version,
                        String projectId, boolean fromModrinth, ModMetadata metadata) {
    }

    public record Update(String fileName, ModrinthClient.ModVersion current, ModrinthClient.ModVersion latest) {
    }

    /** Files Modrinth recognises (by hash) and the ones with a newer version. */
    public record UpdateCheck(Map<String, ModrinthClient.ModVersion> known, Map<String, Update> updates) {
    }

    private final InstanceStore store;
    private final ModrinthClient modrinth;
    private final ModInstaller installer;

    public ContentManager(InstanceStore store, ModrinthClient modrinth, Downloader downloader) {
        this.store = store;
        this.modrinth = modrinth;
        this.installer = new ModInstaller(modrinth, downloader);
    }

    public ModrinthClient modrinth() {
        return modrinth;
    }

    public Path dir(Instance instance, ContentType type) {
        return store.gameDir(instance).resolve(type.folder);
    }

    public static Unsupported unsupported(Instance instance, ContentType type) {
        return switch (type) {
            case MOD -> "none".equals(instance.loader) || instance.loader == null ? Unsupported.NO_LOADER : null;
            case SHADER -> "fabric".equals(instance.loader) && GameVersions.atLeast(instance.gameVersion, "1.16.5")
                    ? null : Unsupported.NO_SHADER_LOADER;
            case RESOURCE_PACK -> null;
        };
    }

    /** Modrinth category to filter search results by, or null for none. */
    public static String searchLoader(Instance instance, ContentType type) {
        return switch (type) {
            case MOD -> instance.loader;
            case SHADER -> "iris";
            case RESOURCE_PACK -> null;
        };
    }

    // ---- what is installed -----------------------------------------------------------------------------------

    public List<Entry> list(Instance instance, ContentType type) throws IOException {
        Path dir = dir(instance, type);
        List<Entry> out = new ArrayList<>();
        if (!Files.isDirectory(dir)) return out;
        Path gameDir = store.gameDir(instance);
        String activeShader = type == ContentType.SHADER ? PresetApplier.activeShaderPack(gameDir) : null;
        List<String> packs = type == ContentType.RESOURCE_PACK
                ? PresetApplier.resourcePacks(OptionsFile.load(gameDir.resolve("options.txt"))) : List.of();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(dir)) {
            for (Path file : files) {
                String name = file.getFileName().toString();
                if (name.startsWith(".") || name.endsWith(".part") || Files.isSymbolicLink(file)) continue;
                boolean directory = Files.isDirectory(file, LinkOption.NOFOLLOW_LINKS);
                if (directory && type == ContentType.MOD) continue;
                if (!directory && !type.accepts(name)) continue;
                boolean disabled = !directory && name.endsWith(ContentType.DISABLED);
                String base = disabled ? name.substring(0, name.length() - ContentType.DISABLED.length()) : name;
                if (disabled && Files.exists(dir.resolve(base))) continue;
                boolean active = switch (type) {
                    case MOD -> !disabled;
                    case SHADER -> base.equals(activeShader);
                    case RESOURCE_PACK -> packs.contains("file/" + base) || packs.contains(base);
                };
                Instance.InstalledMod record = instance.findFile(base);
                ModMetadata meta = type == ContentType.MOD ? ModMetadata.read(file) : null;
                String title = record != null && record.title != null ? record.title
                        : meta != null ? meta.name() : stripExtension(base);
                String version = record != null && record.versionNumber != null ? record.versionNumber
                        : meta != null ? meta.version() : null;
                long size = directory ? -1 : Files.size(file);
                boolean modrinthFile = record != null && "modrinth".equals(record.source);
                out.add(new Entry(base, directory, active, size, title, version,
                        modrinthFile ? record.projectId : null, modrinthFile, meta));
            }
        }
        out.sort(Comparator.comparing((Entry e) -> e.title().toLowerCase(Locale.ROOT)));
        return out;
    }

    /** Mod ids of every Fabric mod jar in the instance (enabled or not). */
    public Set<String> modIds(Instance instance) throws IOException {
        Set<String> ids = new HashSet<>();
        for (Entry e : list(instance, ContentType.MOD)) {
            if (e.metadata() != null) {
                ids.add(e.metadata().id());
                ids.addAll(e.metadata().provides());
            }
        }
        return ids;
    }

    static String stripExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private Path pathOf(Instance instance, ContentType type, String fileName) throws IOException {
        Path dir = dir(instance, type);
        String safe = SafePaths.fileName(fileName);
        Path enabled = dir.resolve(safe);
        if (Files.exists(enabled, LinkOption.NOFOLLOW_LINKS)) return enabled;
        Path disabled = dir.resolve(safe + ContentType.DISABLED);
        if (Files.exists(disabled, LinkOption.NOFOLLOW_LINKS)) return disabled;
        throw new IOException("Not installed: " + fileName);
    }

    // ---- changes ----------------------------------------------------------------------------------------------

    /** Mods: enabled mods load, disabled ones keep their file with {@code .disabled} added. */
    public void setModEnabled(Instance instance, String fileName, boolean enabled) throws IOException {
        Path current = pathOf(instance, ContentType.MOD, fileName);
        Path enabledPath = dir(instance, ContentType.MOD).resolve(SafePaths.fileName(fileName));
        Path target = enabled ? enabledPath : enabledPath.resolveSibling(enabledPath.getFileName() + ContentType.DISABLED);
        if (current.equals(target)) return;
        Files.move(current, target, StandardCopyOption.ATOMIC_MOVE);
    }

    /** Shader packs: selects this pack in Iris and turns shaders on, or turns shaders off. */
    public void setShaderActive(Instance instance, String fileName, boolean active) throws IOException {
        Path gameDir = store.gameDir(instance);
        if (active) {
            pathOf(instance, ContentType.SHADER, fileName);
            PresetApplier.useShaderPack(gameDir, SafePaths.fileName(fileName));
        } else {
            PresetApplier.turnOffShaders(gameDir);
        }
    }

    public void setResourcePackActive(Instance instance, PresetApplier.GameInfo game, String fileName, boolean active)
            throws IOException {
        pathOf(instance, ContentType.RESOURCE_PACK, fileName);
        PresetApplier.setResourcePack(store.gameDir(instance), game, SafePaths.fileName(fileName), active);
    }

    /** Deletes the file (or shader/resource pack folder) and forgets it. */
    public void remove(Instance instance, ContentType type, String fileName, PresetApplier.GameInfo game)
            throws IOException {
        Path path = pathOf(instance, type, fileName);
        Path gameDir = store.gameDir(instance);
        if (type == ContentType.SHADER && fileName.equals(PresetApplier.activeShaderPack(gameDir))) {
            PresetApplier.turnOffShaders(gameDir);
        }
        if (type == ContentType.RESOURCE_PACK && PresetApplier.resourcePackOn(gameDir, fileName)) {
            PresetApplier.setResourcePack(gameDir, game, fileName, false);
        }
        if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
            Path dir = dir(instance, type).toRealPath();
            try (Stream<Path> walk = Files.walk(path)) {
                List<Path> all = walk.sorted(Comparator.reverseOrder()).toList();
                for (Path p : all) {
                    // Never follow a link out of the pack folder.
                    if (!Files.isSymbolicLink(p) && !p.toRealPath().startsWith(dir)) throw new IOException("Outside: " + p);
                    Files.delete(p);
                }
            }
        } else {
            Files.delete(path);
        }
        Instance.InstalledMod record = instance.findFile(fileName);
        if (record != null) {
            instance.mods.remove(record);
            store.save(instance);
        }
    }

    /**
     * Installs a Modrinth project and what it needs: required mod dependencies, and Iris (with Sodium) for a shader
     * pack. Dependencies already in the instance, even ones added by hand, are not downloaded again.
     *
     * @return the files that were written, the requested project first
     */
    public List<ModrinthClient.ModVersion> install(Instance instance, ContentType type, String projectId, String title,
                                                   ProgressListener progress) throws IOException {
        Unsupported why = unsupported(instance, type);
        if (why != null) throw new IOException("Cannot add " + type.modrinthType + " to this instance: " + why);
        progress.stage("Finding " + (title != null ? title : projectId) + " on Modrinth");
        List<ModrinthClient.ModVersion> written = new ArrayList<>();
        if (type == ContentType.MOD) {
            Set<String> present = presentProjects(instance);
            present.remove(projectId);
            List<ModrinthClient.ModVersion> versions = installer.resolve(List.of(projectId), instance.gameVersion,
                    instance.loader, present, progress);
            if (versions.isEmpty()) throw new NoCompatibleVersion(projectId);
            installer.install(instance, dir(instance, ContentType.MOD), versions, ContentType.MOD, progress);
            written.addAll(versions);
        } else {
            ModrinthClient.ModVersion version = modrinth.best(projectId, instance.gameVersion,
                    type.modrinthLoader(instance.loader));
            if (version == null && type == ContentType.SHADER) {
                // Most packs are tagged for both; some only for OptiFine, whose format Iris reads.
                version = modrinth.best(projectId, instance.gameVersion, "optifine");
            }
            if (version == null) throw new NoCompatibleVersion(projectId);
            if (type == ContentType.SHADER && !modIds(instance).contains("iris")) {
                progress.stage("Installing Iris for shader packs");
                Set<String> present = presentProjects(instance);
                List<ModrinthClient.ModVersion> iris = installer.resolve(List.of("iris"), instance.gameVersion,
                        "fabric", present, progress);
                installer.install(instance, dir(instance, ContentType.MOD), iris, ContentType.MOD, progress);
                written.addAll(iris);
            }
            installer.install(instance, dir(instance, type), List.of(version), type, progress);
            written.add(0, version);
        }
        if (title != null) {
            // The request may name a slug; the record holds Modrinth's project id.
            Instance.InstalledMod record = instance.findMod(written.get(0).projectId());
            if (record != null) record.title = title;
        }
        store.save(instance);
        return written;
    }

    /** Thrown when a project has no file for this Minecraft version and loader. */
    public static final class NoCompatibleVersion extends IOException {
        public final String projectId;

        NoCompatibleVersion(String projectId) {
            super("No version of " + projectId + " for this Minecraft version");
            this.projectId = projectId;
        }
    }

    /** Modrinth projects of the mod jars already in the instance, found by file hash. */
    private Set<String> presentProjects(Instance instance) throws IOException {
        Set<String> ids = new HashSet<>();
        for (Instance.InstalledMod m : instance.mods) {
            if (m.type == null && m.projectId != null && "modrinth".equals(m.source)) ids.add(m.projectId);
        }
        Map<String, String> hashes = hashes(instance, ContentType.MOD);
        if (!hashes.isEmpty()) {
            for (ModrinthClient.ModVersion v : modrinth.versionsByHash(hashes.keySet()).values()) ids.add(v.projectId());
        }
        return ids;
    }

    /** SHA-512 of each file of a type (enabled or not) mapped to its enabled file name. */
    private Map<String, String> hashes(Instance instance, ContentType type) throws IOException {
        Map<String, String> out = new LinkedHashMap<>();
        for (Entry e : list(instance, type)) {
            if (e.directory()) continue;
            Path path = pathOf(instance, type, e.fileName());
            out.put(Hashing.hex(path, "SHA-512").toLowerCase(Locale.ROOT), e.fileName());
        }
        return out;
    }

    // ---- updates ----------------------------------------------------------------------------------------------

    public UpdateCheck checkUpdates(Instance instance, ContentType type) throws IOException {
        Map<String, String> hashes = hashes(instance, type);
        Map<String, ModrinthClient.ModVersion> known = new HashMap<>();
        Map<String, Update> updates = new LinkedHashMap<>();
        if (hashes.isEmpty() || unsupported(instance, type) != null) return new UpdateCheck(known, updates);
        Map<String, ModrinthClient.ModVersion> current = modrinth.versionsByHash(hashes.keySet());
        Map<String, ModrinthClient.ModVersion> latest = modrinth.latestByHash(hashes.keySet(),
                type.modrinthLoader(instance.loader), instance.gameVersion);
        for (Map.Entry<String, String> h : hashes.entrySet()) {
            ModrinthClient.ModVersion now = current.get(h.getKey());
            if (now == null) continue;
            known.put(h.getValue(), now);
            ModrinthClient.ModVersion next = latest.get(h.getKey());
            if (next != null && !next.versionId().equals(now.versionId()) && next.projectId().equals(now.projectId())
                    && stability(next.versionType()) <= stability(now.versionType())) {
                updates.put(h.getValue(), new Update(h.getValue(), now, next));
            }
        }
        return new UpdateCheck(known, updates);
    }

    /** A player on releases is not moved to a beta; one already on a beta may get the next beta or a release. */
    static int stability(String versionType) {
        if ("release".equals(versionType)) return 0;
        if ("beta".equals(versionType)) return 1;
        return 2;
    }

    public void update(Instance instance, ContentType type, List<Update> updates, PresetApplier.GameInfo game,
                       ProgressListener progress) throws IOException {
        if (updates.isEmpty()) return;
        Path gameDir = store.gameDir(instance);
        String activeShader = type == ContentType.SHADER ? PresetApplier.activeShaderPack(gameDir) : null;
        List<ModrinthClient.ModVersion> versions = new ArrayList<>();
        for (Update u : updates) {
            // Files added by hand become known to the installer, so the old file is replaced instead of kept.
            Instance.InstalledMod record = instance.findFile(u.fileName());
            if (record == null) {
                record = new Instance.InstalledMod();
                record.fileName = u.fileName();
                instance.mods.add(record);
            }
            record.projectId = u.current().projectId();
            record.source = "modrinth";
            versions.add(u.latest());
        }
        installer.install(instance, dir(instance, type), versions, type, progress);
        for (Update u : updates) {
            String fresh = u.latest().fileName();
            if (fresh.equals(u.fileName())) continue;
            if (type == ContentType.SHADER && u.fileName().equals(activeShader)) PresetApplier.useShaderPack(gameDir, fresh);
            if (type == ContentType.RESOURCE_PACK && PresetApplier.resourcePackOn(gameDir, u.fileName())) {
                PresetApplier.setResourcePack(gameDir, game, u.fileName(), false);
                PresetApplier.setResourcePack(gameDir, game, fresh, true);
            }
        }
        store.save(instance);
    }
}

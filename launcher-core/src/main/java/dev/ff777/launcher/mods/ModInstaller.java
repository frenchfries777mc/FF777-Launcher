package dev.ff777.launcher.mods;

import dev.ff777.launcher.instance.Instance;
import dev.ff777.launcher.util.Downloader;
import dev.ff777.launcher.util.Hashing;
import dev.ff777.launcher.util.Hashing.Checksum;
import dev.ff777.launcher.util.ProgressListener;
import dev.ff777.launcher.util.SafePaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Resolves Modrinth mods with their required dependencies and installs them into an instance. */
public final class ModInstaller {
    private final ModrinthClient modrinth;
    private final Downloader downloader;

    public ModInstaller(ModrinthClient modrinth, Downloader downloader) {
        this.modrinth = modrinth;
        this.downloader = downloader;
    }

    /**
     * Resolves the requested projects (slugs or ids) plus every required dependency. Projects without a version
     * for this game version are skipped with a warning instead of failing the whole install.
     */
    public List<ModrinthClient.ModVersion> resolve(List<String> projects, String gameVersion, String loader,
                                                   ProgressListener progress) throws IOException {
        return resolve(projects, gameVersion, loader, java.util.Set.of(), progress);
    }

    /**
     * Like {@link #resolve(List, String, String, ProgressListener)}, but required dependencies whose Modrinth
     * project is in {@code present} are not added again: the player may have put them in by hand under another
     * file name, and two copies of one mod stop the game from starting.
     */
    public List<ModrinthClient.ModVersion> resolve(List<String> projects, String gameVersion, String loader,
                                                   java.util.Set<String> present, ProgressListener progress)
            throws IOException {
        Map<String, ModrinthClient.ModVersion> chosen = new LinkedHashMap<>();
        Deque<String> queue = new ArrayDeque<>(projects);
        while (!queue.isEmpty()) {
            String project = queue.poll();
            if (chosen.containsKey(project)) continue;
            ModrinthClient.ModVersion version = modrinth.best(project, gameVersion, loader);
            if (version == null) {
                progress.warn(project + ": no " + loader + " version for Minecraft " + gameVersion + ", skipped");
                continue;
            }
            if (chosen.containsKey(version.projectId())) continue;
            chosen.put(version.projectId(), version);
            for (ModrinthClient.Dependency dep : version.dependencies()) {
                if (!"required".equals(dep.type()) || dep.projectId() == null) continue;
                if (chosen.containsKey(dep.projectId()) || present.contains(dep.projectId())) continue;
                queue.add(dep.projectId());
            }
        }
        for (ModrinthClient.ModVersion version : chosen.values()) {
            for (ModrinthClient.Dependency dep : version.dependencies()) {
                if ("incompatible".equals(dep.type()) && dep.projectId() != null && chosen.containsKey(dep.projectId())) {
                    progress.warn(version.fileName() + " is marked incompatible with " + chosen.get(dep.projectId()).fileName());
                }
            }
        }
        return new ArrayList<>(chosen.values());
    }

    public void install(Instance instance, Path modsDir, List<ModrinthClient.ModVersion> versions,
                        ProgressListener progress) throws IOException {
        install(instance, modsDir, versions, ContentType.MOD, progress);
    }

    /**
     * Downloads the files into {@code dir} and records them in the instance. An older file of the same project is
     * replaced; if the player had disabled it, the new file is disabled too.
     */
    public void install(Instance instance, Path dir, List<ModrinthClient.ModVersion> versions, ContentType type,
                        ProgressListener progress) throws IOException {
        Path modsDir = dir;
        Files.createDirectories(modsDir);
        List<Downloader.Task> tasks = new ArrayList<>();
        for (ModrinthClient.ModVersion v : versions) {
            String fileName = SafePaths.fileName(v.fileName());
            if (!type.accepts(fileName) || fileName.endsWith(ContentType.DISABLED)) {
                throw new IOException("Unexpected file for " + type.modrinthType + ": " + fileName);
            }
            Checksum checksum = v.sha512() != null ? Checksum.sha512(v.sha512()) : Checksum.sha1(v.sha1());
            tasks.add(new Downloader.Task(v.url(), modsDir.resolve(fileName), checksum, v.size()));
        }
        progress.stage("Downloading " + versions.size() + " " + (type == ContentType.MOD ? "mods" : "files"));
        downloader.run(tasks, progress);

        for (ModrinthClient.ModVersion v : versions) {
            // Every older file of the project goes: a file swapped by hand can leave more than one record of it.
            Instance.InstalledMod old = null;
            boolean anyDisabled = false;
            boolean anyActive = false;
            for (Instance.InstalledMod m : new ArrayList<>(instance.mods)) {
                if (!v.projectId().equals(m.projectId)) continue;
                if (m.fileName != null) {
                    String oldName = SafePaths.fileName(m.fileName);
                    Path active = modsDir.resolve(oldName);
                    Path disabled = modsDir.resolve(oldName + ContentType.DISABLED);
                    boolean same = oldName.equals(v.fileName());
                    if (Files.exists(disabled)) anyDisabled = true;
                    if (!same && Files.exists(active)) anyActive = true;
                    Files.deleteIfExists(disabled);
                    if (!same) Files.deleteIfExists(active);
                }
                if (old == null) old = m;
                else instance.mods.remove(m);
            }
            boolean wasDisabled = anyDisabled && !anyActive;
            if (wasDisabled) {
                Path fresh = modsDir.resolve(SafePaths.fileName(v.fileName()));
                Files.move(fresh, fresh.resolveSibling(fresh.getFileName() + ContentType.DISABLED),
                        StandardCopyOption.REPLACE_EXISTING);
            }
            if (old == null) {
                old = new Instance.InstalledMod();
                instance.mods.add(old);
            }
            old.type = type == ContentType.MOD ? null : type.modrinthType;
            old.source = "modrinth";
            old.projectId = v.projectId();
            old.versionId = v.versionId();
            old.versionNumber = v.versionNumber();
            old.fileName = v.fileName();
            old.sha512 = v.sha512();
            old.versionType = v.versionType();
            progress.info("Installed " + v.fileName() + " (" + v.versionType() + ")");
        }
    }

    /** Copies a mod jar from disk (e.g. a locally built FF777 Client mod) into the instance. */
    public void installLocal(Instance instance, Path modsDir, Path jar, ProgressListener progress) throws IOException {
        if (!Files.isRegularFile(jar)) throw new IOException("No such file: " + jar);
        String fileName = SafePaths.fileName(jar.getFileName().toString());
        if (!fileName.endsWith(".jar")) throw new IOException("Not a jar: " + fileName);
        Files.createDirectories(modsDir);
        Files.copy(jar, modsDir.resolve(fileName), StandardCopyOption.REPLACE_EXISTING);
        Instance.InstalledMod mod = instance.findMod(fileName);
        if (mod == null) {
            mod = new Instance.InstalledMod();
            instance.mods.add(mod);
        }
        mod.source = "local";
        mod.projectId = fileName;
        mod.fileName = fileName;
        mod.sha512 = Hashing.hex(modsDir.resolve(fileName), "SHA-512");
        progress.info("Installed local mod " + fileName);
    }
}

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
                if (chosen.containsKey(dep.projectId())) continue;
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
        Files.createDirectories(modsDir);
        List<Downloader.Task> tasks = new ArrayList<>();
        for (ModrinthClient.ModVersion v : versions) {
            String fileName = SafePaths.fileName(v.fileName());
            if (!fileName.endsWith(".jar")) throw new IOException("Not a jar: " + fileName);
            Checksum checksum = v.sha512() != null ? Checksum.sha512(v.sha512()) : Checksum.sha1(v.sha1());
            tasks.add(new Downloader.Task(v.url(), modsDir.resolve(fileName), checksum, v.size()));
        }
        progress.stage("Downloading " + versions.size() + " mods");
        downloader.run(tasks, progress);

        for (ModrinthClient.ModVersion v : versions) {
            Instance.InstalledMod old = instance.findMod(v.projectId());
            if (old != null && old.fileName != null && !old.fileName.equals(v.fileName())) {
                Files.deleteIfExists(modsDir.resolve(SafePaths.fileName(old.fileName)));
            }
            if (old == null) {
                old = new Instance.InstalledMod();
                instance.mods.add(old);
            }
            old.source = "modrinth";
            old.projectId = v.projectId();
            old.versionId = v.versionId();
            old.versionNumber = v.versionNumber();
            old.fileName = v.fileName();
            old.sha512 = v.sha512();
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

package dev.ff777.launcher.crash;

import dev.ff777.launcher.crash.CrashReport.Action;
import dev.ff777.launcher.crash.CrashReport.ActionType;
import dev.ff777.launcher.crash.CrashReport.Finding;
import dev.ff777.launcher.crash.CrashReport.Kind;
import dev.ff777.launcher.crash.CrashReport.Mod;
import dev.ff777.launcher.mods.ContentType;
import dev.ff777.launcher.mods.ModMetadata;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the logs of a game that crashed and names the cause in terms a player can act on: which mod, and what to
 * do about it. Every rule is a plain text match on what Fabric, Mixin, the JVM and Minecraft print, so the analysis
 * works offline and for every game version.
 */
public final class CrashAnalyzer {
    /** Read at most this much of each file; crash logs are small, but a runaway log is not. */
    private static final int MAX_BYTES = 4 << 20;

    /** Mod ids that are the game, the loader or a library: never the culprit. */
    private static final Set<String> PLATFORM = Set.of("minecraft", "java", "fabricloader", "fabric-loader",
            "mixinextras", "fabric-api", "fabric", "legacy-fabric-api");

    private static final Pattern DEPENDS = Pattern.compile(
            "Mod '([^']+)' \\(([^)]+)\\) (\\S+) requires (.+?) of (?:mod )?(?:'([^']+)' \\(([^)]+)\\)|([\\w.-]+))"
                    + "(?:, which is missing|, but only the wrong version is present: (\\S+?)!?$)");
    private static final Pattern BREAKS = Pattern.compile(
            "Mod '([^']+)' \\(([^)]+)\\) (\\S+) is incompatible with (.+?) of (?:mod )?(?:'([^']+)' \\(([^)]+)\\)|([\\w.-]+))");
    private static final Pattern INSTALL_HINT = Pattern.compile("^\\s*- Install ([\\w.-]+), ");
    private static final Pattern MIXIN_MOD = Pattern.compile(
            "(?:Mixin apply for mod ([\\w.-]+) failed|from mod ([\\w.-]+)(?:\\]| failed| ->)|Mixin \\[[^\\]]*\\] from mod ([\\w.-]+))");
    private static final Pattern MIXIN_CONFIG = Pattern.compile("([\\w.-]+\\.mixins?(?:\\.[\\w-]+)*\\.json|mixins\\.[\\w.-]+\\.json)");
    private static final Pattern MIXIN_ERROR = Pattern.compile(
            "MixinApplyError|MixinTransformerError|InvalidInjectionException|InjectionError|MixinPreProcessorException"
                    + "|InvalidMixinException|Critical injection failure|Mixin apply.*failed");
    private static final Pattern FRAME = Pattern.compile("^\\s*at ([\\w$.]+)\\.([\\w$<>]+)\\(");
    private static final Pattern HANDLER = Pattern.compile("(?:handler|redirect|modify|wrapOperation|localvar|constant)"
            + "\\$[\\w]+\\$([a-z0-9_-]+)\\$");
    private static final Pattern CLASS_VERSION = Pattern.compile(
            "UnsupportedClassVersionError: ([\\w/$.]+) has been compiled by a more recent version");
    private static final Pattern FABRIC_MODS = Pattern.compile("^\\s+([\\w.-]+): (.+?) (\\S+)$");
    private static final Pattern GL_FAILURE = Pattern.compile(
            "GLFW error 6554[23]|WGL: The driver does not appear to support OpenGL|Pixel format not accelerated"
                    + "|Couldn't set pixel format|No OpenGL context|Unable to create OpenGL context"
                    + "|OpenGL [0-9.]+ \\(or newer\\) is not supported|GL_ARB_vertex_shader|Failed to create window"
                    + "|The driver does not appear to support OpenGL|LWJGLException: Pixel format");
    private static final Pattern GPU_LINE = Pattern.compile(
            "OpenGL (?:Vendor|Renderer): |\\]: GPU: |GL info: |Graphics card #\\d+ (?:name|vendor): |GL Caps: |Backend API: ");
    private static final Pattern DRIVER_DLL = Pattern.compile(
            "(atio6axx|atioglxx|atig6pxx|amdxx64|nvoglv(?:64|32)|nvd3dumx|ig\\d+icd(?:64|32)|igxelpicd64|igc64|libnvidia-glcore|radeonsi_dri|iris_dri)",
            Pattern.CASE_INSENSITIVE);

    /** Everything the analysis reads. Text inputs may be empty. */
    public record Input(String log, String crashReport, String nativeCrash, Map<String, ModMetadata> mods,
                        int exitCode, Integer memoryMb) {
    }

    private CrashAnalyzer() {
    }

    /**
     * Collects the crash report and logs the game wrote since {@code startedAtMillis} and analyses them.
     *
     * @param captured the game output the launcher received (used when the game died before writing its log)
     */
    public static CrashReport analyze(Path gameDir, long startedAtMillis, List<String> captured, int exitCode,
                                      Integer memoryMb) {
        long since = startedAtMillis - 2000;
        Path crash = newest(gameDir.resolve("crash-reports"), "crash-", ".txt", since);
        Path nativeLog = newest(gameDir, "hs_err_pid", ".log", since);
        Path log = gameDir.resolve("logs").resolve("latest.log");
        if (!fresh(log, since)) log = null;
        String logText = log != null ? read(log) : "";
        if (captured != null && !captured.isEmpty()) {
            // The launcher's copy has what was printed before the log file existed (the loader's own errors).
            logText = String.join("\n", captured) + "\n" + logText;
        }
        Map<String, ModMetadata> mods = new LinkedHashMap<>();
        Path modsDir = gameDir.resolve(ContentType.MOD.folder);
        if (Files.isDirectory(modsDir)) {
            try (DirectoryStream<Path> jars = Files.newDirectoryStream(modsDir, "*.jar")) {
                for (Path jar : jars) {
                    ModMetadata m = ModMetadata.read(jar);
                    if (m != null) mods.put(jar.getFileName().toString(), m);
                }
            } catch (IOException e) {
                // Analyse without mod details.
            }
        }
        List<Finding> findings = analyze(new Input(logText, crash != null ? read(crash) : "",
                nativeLog != null ? read(nativeLog) : "", mods, exitCode, memoryMb));
        return new CrashReport(findings, crash, nativeLog, log, exitCode);
    }

    public static List<Finding> analyze(Input in) {
        List<Finding> out = new ArrayList<>();
        String all = in.log() + "\n" + in.crashReport();
        List<String> lines = all.lines().toList();
        Mods mods = new Mods(in.mods(), in.crashReport());

        duplicates(in.mods(), out);
        loaderErrors(lines, mods, out);
        if (out.isEmpty()) javaVersion(lines, mods, out);
        if (out.isEmpty()) mixins(lines, mods, out);
        boolean outOfMemory = all.contains("java.lang.OutOfMemoryError");
        if (outOfMemory) {
            int current = in.memoryMb() != null ? in.memoryMb() : 2048;
            out.add(new Finding(Kind.OUT_OF_MEMORY, List.of(), firstLine(lines, "OutOfMemoryError"),
                    List.of(new Action(ActionType.MORE_MEMORY, String.valueOf(Math.min(current + 2048, 16384))))));
        }
        graphics(lines, in.nativeCrash(), in.exitCode(), out);
        shaders(lines, out);
        if (all.contains("UnsatisfiedLinkError") || all.contains("Failed to locate library")
                || all.contains("Could not initialize class org.lwjgl")) {
            out.add(new Finding(Kind.BROKEN_FILES, List.of(), firstLine(lines, "UnsatisfiedLinkError", "Failed to locate library"),
                    List.of(new Action(ActionType.REPAIR, null))));
        }
        if (out.isEmpty()) stackCulprit(lines, mods, out);
        if (out.isEmpty()) {
            String evidence = description(in.crashReport());
            if (evidence == null) evidence = firstException(lines);
            out.add(new Finding(Kind.UNKNOWN, List.of(), evidence, List.of(new Action(ActionType.UPDATE_MODS, null))));
        }
        return out;
    }

    // ---- rules ------------------------------------------------------------------------------------------------

    private static void duplicates(Map<String, ModMetadata> jars, List<Finding> out) {
        Map<String, List<String>> byId = new LinkedHashMap<>();
        jars.forEach((file, m) -> byId.computeIfAbsent(m.id(), k -> new ArrayList<>()).add(file));
        byId.forEach((id, files) -> {
            if (files.size() < 2) return;
            List<Mod> mods = new ArrayList<>();
            List<Action> actions = new ArrayList<>();
            for (String file : files) {
                ModMetadata m = jars.get(file);
                mods.add(new Mod(id, m.name() + (m.version() != null ? " " + m.version() : ""), file));
            }
            // Offer to switch off every copy but the newest-looking one (the last by name usually has the higher version).
            List<String> sorted = new ArrayList<>(files);
            sorted.sort(String::compareTo);
            for (int i = 0; i < sorted.size() - 1; i++) actions.add(new Action(ActionType.DISABLE_MOD, sorted.get(i)));
            out.add(new Finding(Kind.DUPLICATE_MOD, mods, String.join(", ", files), actions));
        });
    }

    private static void loaderErrors(List<String> lines, Mods mods, List<Finding> all) {
        List<Finding> out = new ArrayList<>();
        loaderErrors0(lines, mods, out);
        all.addAll(rootCauses(out));
    }

    /**
     * One wrong file makes Fabric print many lines: a mod built for another Minecraft (or Java) version also
     * clashes with every mod that depends on it, and the libraries bundled inside it fail the same check. Those
     * lines are shown only when no such root cause was found; otherwise the root causes come alone.
     */
    static List<Finding> rootCauses(List<Finding> found) {
        List<Finding> roots = new ArrayList<>();
        Set<String> rootIds = new LinkedHashSet<>();
        for (Finding f : found) {
            if ((f.kind() == Kind.WRONG_MINECRAFT_VERSION || f.kind() == Kind.JAVA_VERSION)
                    && f.mods().get(0).fileName() != null) {
                roots.add(f);
                rootIds.add(f.mods().get(0).id());
            }
        }
        if (roots.isEmpty()) return found;
        List<Finding> out = new ArrayList<>(roots);
        for (Finding f : found) {
            if (roots.contains(f)) continue;
            boolean involvesRoot = f.mods().stream().anyMatch(m -> rootIds.contains(m.id()));
            boolean noFile = f.mods().stream().allMatch(m -> m.fileName() == null);
            boolean consequence = involvesRoot
                    || (noFile && (f.kind() == Kind.WRONG_MINECRAFT_VERSION || f.kind() == Kind.JAVA_VERSION));
            if (!consequence) out.add(f);
        }
        return out;
    }

    private static void loaderErrors0(List<String> lines, Mods mods, List<Finding> out) {
        Set<String> seen = new LinkedHashSet<>();
        for (String raw : lines) {
            String line = raw.strip();
            if (line.startsWith("- ")) line = line.substring(2);
            Matcher d = DEPENDS.matcher(line);
            if (d.find()) {
                Mod who = mods.mod(d.group(2), d.group(1));
                String depId = d.group(6) != null ? d.group(6) : d.group(7);
                String depName = d.group(5) != null ? d.group(5) : depId;
                boolean missing = d.group(8) == null;
                if (!seen.add(who.id() + "->" + depId)) continue;
                if (depId.equals("minecraft")) {
                    out.add(new Finding(Kind.WRONG_MINECRAFT_VERSION, List.of(who), line, disableOrUpdate(who)));
                } else if (depId.equals("java")) {
                    out.add(new Finding(Kind.JAVA_VERSION, List.of(who), line, disable(who)));
                } else if (missing) {
                    List<Action> actions = new ArrayList<>();
                    String project = modrinthProject(depId);
                    if (project != null) actions.add(new Action(ActionType.INSTALL_MOD, project));
                    actions.addAll(disable(who));
                    Mod dep = new Mod(depId, depName, null);
                    out.add(new Finding(Kind.MISSING_DEPENDENCY, List.of(who, dep), line, actions));
                } else {
                    Mod dep = mods.mod(depId, depName);
                    List<Action> actions = new ArrayList<>();
                    actions.add(new Action(ActionType.UPDATE_MODS, null));
                    actions.addAll(disable(who));
                    out.add(new Finding(Kind.INCOMPATIBLE_MODS, List.of(who, dep), line, actions));
                }
                continue;
            }
            Matcher b = BREAKS.matcher(line);
            if (b.find()) {
                Mod who = mods.mod(b.group(2), b.group(1));
                String otherId = b.group(6) != null ? b.group(6) : b.group(7);
                Mod other = mods.mod(otherId, b.group(5) != null ? b.group(5) : otherId);
                if (!seen.add(who.id() + "x" + otherId)) continue;
                List<Action> actions = new ArrayList<>(disable(who));
                actions.addAll(disable(other));
                out.add(new Finding(Kind.INCOMPATIBLE_MODS, List.of(who, other), line, actions));
                continue;
            }
        }
        // Fabric prints its suggested fixes before the details; a suggestion only adds what the details did not say.
        for (String raw : lines) {
            Matcher h = INSTALL_HINT.matcher(raw);
            if (!h.find() || seen.stream().anyMatch(s -> s.endsWith("->" + h.group(1)))) continue;
            String project = modrinthProject(h.group(1));
            if (project != null && seen.add("?->" + h.group(1))) {
                out.add(new Finding(Kind.MISSING_DEPENDENCY, List.of(new Mod(h.group(1), h.group(1), null)),
                        raw.strip(), List.of(new Action(ActionType.INSTALL_MOD, project))));
            }
        }
    }

    private static void javaVersion(List<String> lines, Mods mods, List<Finding> out) {
        for (String line : lines) {
            Matcher m = CLASS_VERSION.matcher(line);
            if (!m.find()) continue;
            Mod who = mods.byClass(m.group(1).replace('/', '.'));
            out.add(new Finding(Kind.JAVA_VERSION, who == null ? List.of() : List.of(who), line.strip(),
                    who == null ? List.of(new Action(ActionType.UPDATE_MODS, null)) : disable(who)));
            return;
        }
    }

    private static void mixins(List<String> lines, Mods mods, List<Finding> out) {
        boolean error = false;
        String evidence = null;
        Map<String, Mod> culprits = new LinkedHashMap<>();
        int window = 0;
        for (String line : lines) {
            if (!error && MIXIN_ERROR.matcher(line).find()) {
                error = true;
                evidence = line.strip();
            }
            // Warnings that name mods are common before any error; only the lines of the error itself count.
            if (!error) continue;
            if (++window > 60) break;
            Matcher m = MIXIN_MOD.matcher(line);
            if (m.find()) {
                String id = m.group(1) != null ? m.group(1) : m.group(2) != null ? m.group(2) : m.group(3);
                if (!PLATFORM.contains(id)) culprits.putIfAbsent(id, mods.mod(id, id));
            }
            Matcher c = MIXIN_CONFIG.matcher(line);
            while (c.find()) {
                Mod mod = mods.byMixinConfig(c.group(1));
                if (mod != null && !PLATFORM.contains(mod.id())) culprits.putIfAbsent(mod.id(), mod);
            }
            if (culprits.size() >= 2) break;
        }
        if (!error) return;
        List<Mod> found = new ArrayList<>(culprits.values());
        List<Action> actions = new ArrayList<>();
        actions.add(new Action(ActionType.UPDATE_MODS, null));
        for (Mod m : found) actions.addAll(disable(m));
        out.add(new Finding(Kind.MIXIN_FAILURE, found, evidence, actions));
    }

    private static void graphics(List<String> lines, String nativeCrash, int exitCode, List<Finding> out) {
        String evidence = null;
        for (String line : lines) {
            if (GL_FAILURE.matcher(line).find()) {
                evidence = line.strip();
                break;
            }
        }
        String vendor = null;
        if (nativeCrash != null && !nativeCrash.isEmpty()) {
            for (String line : nativeCrash.lines().toList()) {
                if (!line.contains("Problematic frame") && !line.startsWith("C  [") && !line.startsWith("# C  [")) continue;
                Matcher d = DRIVER_DLL.matcher(line);
                if (d.find()) {
                    vendor = vendorOf(d.group(1));
                    if (evidence == null) evidence = line.replace("#", "").strip();
                    break;
                }
            }
            if (evidence == null) {
                Matcher d = DRIVER_DLL.matcher(nativeCrash);
                if (d.find()) {
                    vendor = vendorOf(d.group(1));
                    evidence = "Native crash in " + d.group(1);
                }
            }
        }
        if (evidence == null && (exitCode == -1073741819 || exitCode == -805306369)) {
            // 0xC0000005 / 0xD0000001 on Windows: an access violation, nearly always in the graphics driver.
            evidence = "Exit code " + exitCode + " (access violation)";
        }
        if (evidence == null) return;
        if (vendor == null) {
            // Only lines that name the graphics card; words like "configuration" contain driver-like fragments.
            for (String line : lines) {
                if (GPU_LINE.matcher(line).find()) {
                    vendor = vendorOf(line);
                    if (vendor != null) break;
                }
            }
        }
        List<Action> actions = new ArrayList<>();
        String page = driverPage(vendor);
        if (page != null) actions.add(new Action(ActionType.DRIVER_PAGE, page));
        actions.add(new Action(ActionType.LOW_PRESET, null));
        out.add(new Finding(Kind.GRAPHICS_DRIVER, List.of(), evidence, actions));
    }

    private static void shaders(List<String> lines, List<Finding> out) {
        for (String line : lines) {
            String l = line.toLowerCase(Locale.ROOT);
            boolean irisFrame = l.contains("at net.irisshaders.") || l.contains("at net.coderbot.iris.");
            boolean message = l.contains("failed to load shaderpack") || l.contains("shader compilation failed")
                    || l.contains("failed to compile") && l.contains("shader") || l.contains("couldn't load shader pack")
                    || l.contains("error loading shader pack") || l.contains("shaderpack") && l.contains("exception");
            if (irisFrame || message) {
                out.add(new Finding(Kind.SHADER_ERROR, List.of(), line.strip(),
                        List.of(new Action(ActionType.DISABLE_SHADERS, null))));
                return;
            }
        }
    }

    /** Counts which mod's code (or mixin handler) appears in the first exception's stack. */
    private static void stackCulprit(List<String> lines, Mods mods, List<Finding> out) {
        Map<String, Integer> score = new LinkedHashMap<>();
        Map<String, Mod> found = new HashMap<>();
        String evidence = null;
        int frames = 0;
        boolean inTrace = false;
        for (String line : lines) {
            Matcher f = FRAME.matcher(line);
            if (!f.find()) {
                if (inTrace && !line.strip().startsWith("Caused by") && !line.strip().startsWith("...")) {
                    if (frames > 0 && !score.isEmpty()) break;
                    inTrace = false;
                }
                if (isExceptionLine(line) && evidence == null) evidence = line.strip();
                continue;
            }
            inTrace = true;
            if (++frames > 400) break;
            String cls = f.group(1);
            Mod mod = null;
            Matcher h = HANDLER.matcher(f.group(2));
            if (h.find() && !PLATFORM.contains(h.group(1))) mod = mods.mod(h.group(1), h.group(1));
            if (mod == null) mod = mods.byClass(cls);
            if (mod == null || PLATFORM.contains(mod.id())) continue;
            // Frames nearer the top of the trace matter more.
            score.merge(mod.id(), frames <= 5 ? 3 : 1, Integer::sum);
            found.putIfAbsent(mod.id(), mod);
        }
        if (score.isEmpty()) return;
        List<Map.Entry<String, Integer>> ranked = new ArrayList<>(score.entrySet());
        ranked.sort((a, b) -> b.getValue() - a.getValue());
        List<Mod> culprits = new ArrayList<>();
        for (int i = 0; i < Math.min(2, ranked.size()); i++) culprits.add(found.get(ranked.get(i).getKey()));
        List<Action> actions = new ArrayList<>();
        actions.add(new Action(ActionType.UPDATE_MODS, null));
        for (Mod m : culprits) actions.addAll(disable(m));
        out.add(new Finding(Kind.MOD_ERROR, culprits, evidence, actions));
    }

    // ---- helpers ----------------------------------------------------------------------------------------------

    private static List<Action> disable(Mod mod) {
        return mod.fileName() == null ? List.of() : List.of(new Action(ActionType.DISABLE_MOD, mod.fileName()));
    }

    private static List<Action> disableOrUpdate(Mod mod) {
        List<Action> actions = new ArrayList<>();
        actions.add(new Action(ActionType.UPDATE_MODS, null));
        actions.addAll(disable(mod));
        return actions;
    }

    /**
     * The Modrinth project for a Fabric mod id. Most popular mods use their id as the slug; Fabric API's modules
     * are all provided by the one "fabric-api" project. Ids with characters a slug cannot have are skipped.
     */
    static String modrinthProject(String modId) {
        if (modId.equals("fabric") || modId.startsWith("fabric-") && (modId.endsWith("-v0") || modId.endsWith("-v1")
                || modId.endsWith("-v2") || modId.endsWith("-v3") || modId.equals("fabric-api-base")
                || modId.equals("fabric-renderer-indigo"))) return "fabric-api";
        if (PLATFORM.contains(modId) && !modId.equals("fabric-api")) return null;
        return modId.matches("[a-z0-9_-]{2,64}") ? modId.replace('_', '-') : null;
    }

    /** Vendor from a driver file name or a line that names the graphics card; null for software or unknown. */
    static String vendorOf(String text) {
        String t = text.toLowerCase(Locale.ROOT);
        if (t.contains("llvmpipe") || t.contains("softpipe")) return null;
        if (t.matches("(?s).*\\b(nvoglv\\d+|nvd3dum\\w*|libnvidia\\S*)\\b.*") || t.contains("nvidia") || t.contains("geforce")) {
            return "nvidia";
        }
        if (t.matches("(?s).*\\b(atio6axx|atioglxx|atig6pxx|amdxx64|radeonsi_dri)\\b.*") || t.contains("radeon")
                || t.matches("(?s).*\\bamd\\b.*")) return "amd";
        if (t.matches("(?s).*\\b(ig\\d+icd(64|32)|igxelpicd64|igc64|iris_dri)\\b.*") || t.contains("intel")) return "intel";
        return null;
    }

    public static String driverPage(String vendor) {
        if (vendor == null) return null;
        return switch (vendor) {
            case "nvidia" -> "https://www.nvidia.com/Download/index.aspx";
            case "amd" -> "https://www.amd.com/en/support/download/drivers.html";
            case "intel" -> "https://www.intel.com/content/www/us/en/support/detect.html";
            default -> null;
        };
    }

    private static boolean isExceptionLine(String line) {
        String s = line.strip();
        return s.matches("^(Caused by: |Exception in thread \"[^\"]*\" )?([a-z][\\w$]*\\.)+[A-Z][\\w$]*(Exception|Error|Throwable)(: .*)?$");
    }

    private static String firstException(List<String> lines) {
        for (String line : lines) if (isExceptionLine(line)) return line.strip();
        return null;
    }

    private static String firstLine(List<String> lines, String... needles) {
        for (String line : lines) {
            for (String n : needles) if (line.contains(n)) return line.strip();
        }
        return null;
    }

    private static String description(String crashReport) {
        if (crashReport == null || crashReport.isEmpty()) return null;
        String description = null;
        String exception = null;
        for (String line : crashReport.lines().toList()) {
            if (description == null && line.startsWith("Description: ")) description = line.substring(13).strip();
            else if (description != null && exception == null && !line.isBlank()) {
                exception = line.strip();
                break;
            }
        }
        if (description == null) return null;
        return exception != null ? description + ": " + exception : description;
    }

    private static Path newest(Path dir, String prefix, String suffix, long since) {
        if (!Files.isDirectory(dir)) return null;
        Path best = null;
        long bestTime = Long.MIN_VALUE;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(dir)) {
            for (Path f : files) {
                String name = f.getFileName().toString();
                if (!name.startsWith(prefix) || !name.endsWith(suffix) || !Files.isRegularFile(f)) continue;
                long t = Files.getLastModifiedTime(f).toMillis();
                if (t >= since && t > bestTime) {
                    best = f;
                    bestTime = t;
                }
            }
        } catch (IOException e) {
            return null;
        }
        return best;
    }

    private static boolean fresh(Path file, long since) {
        try {
            return Files.isRegularFile(file) && Files.getLastModifiedTime(file).toMillis() >= since;
        } catch (IOException e) {
            return false;
        }
    }

    static String read(Path file) {
        try (InputStream in = Files.newInputStream(file)) {
            return new String(in.readNBytes(MAX_BYTES), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }

    /** Mod lookups by id, mixin config and class name, from the jars and the crash report's mod list. */
    private static final class Mods {
        private final Map<String, String> fileById = new HashMap<>();
        private final Map<String, String> nameById = new HashMap<>();
        private final Map<String, String> idByMixin = new HashMap<>();
        private final List<Map.Entry<String, String>> packages = new ArrayList<>();

        Mods(Map<String, ModMetadata> jars, String crashReport) {
            jars.forEach((file, m) -> {
                fileById.putIfAbsent(m.id(), file);
                nameById.putIfAbsent(m.id(), m.name());
                for (String alias : m.provides()) fileById.putIfAbsent(alias, file);
                for (String mixin : m.mixinConfigs()) idByMixin.put(mixin, m.id());
                if (!PLATFORM.contains(m.id())) {
                    for (String p : m.packages()) packages.add(Map.entry(p + ".", m.id()));
                }
            });
            // Longest package first, so a mod inside another mod's namespace is matched precisely.
            packages.sort((a, b) -> b.getKey().length() - a.getKey().length());
            if (crashReport != null) {
                boolean inList = false;
                for (String line : crashReport.lines().toList()) {
                    if (line.contains("Fabric Mods:")) {
                        inList = true;
                        continue;
                    }
                    if (inList) {
                        Matcher m = FABRIC_MODS.matcher(line);
                        if (!m.find() || !line.startsWith("\t\t")) {
                            if (!line.startsWith("\t\t")) inList = false;
                            continue;
                        }
                        nameById.putIfAbsent(m.group(1), m.group(2));
                    }
                }
            }
        }

        Mod mod(String id, String fallbackName) {
            String name = nameById.getOrDefault(id, fallbackName == null ? id : fallbackName);
            return new Mod(id, name, fileById.get(id));
        }

        Mod byMixinConfig(String config) {
            String id = idByMixin.get(config);
            return id == null ? null : mod(id, id);
        }

        Mod byClass(String className) {
            for (Map.Entry<String, String> p : packages) {
                if (className.startsWith(p.getKey())) return mod(p.getValue(), p.getValue());
            }
            return null;
        }
    }
}

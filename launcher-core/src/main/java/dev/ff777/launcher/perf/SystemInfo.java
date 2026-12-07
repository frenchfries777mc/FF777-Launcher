package dev.ff777.launcher.perf;

import dev.ff777.launcher.mods.ShaderGrade;
import dev.ff777.launcher.util.OsInfo;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Enough about the computer to suggest a performance preset and how heavy a shader pack it can run. Nothing here
 * leaves the computer.
 */
public record SystemInfo(long memoryMb, int cores, String gpu, GpuTier tier) {
    public enum GpuTier {
        /** Drawing without a graphics card (llvmpipe, Microsoft Basic Render): shaders are out of the question. */
        SOFTWARE,
        /** Graphics built into the processor. */
        INTEGRATED,
        MIDRANGE,
        HIGH_END,
        UNKNOWN
    }

    private static final Pattern LOG_GPU = Pattern.compile("(?:OpenGL Renderer: |\\]: GPU: |GL info: )(.+?)(?: \\((?:Supports )?OpenGL .*)?$");

    /** Detects the computer. {@code logs} are recent game logs, which name the graphics card the game really used. */
    public static SystemInfo detect(OsInfo os, List<Path> logs) {
        long memory = totalMemoryMb();
        int cores = Runtime.getRuntime().availableProcessors();
        String gpu = fromLogs(logs);
        if (gpu == null) gpu = probe(os);
        return new SystemInfo(memory, cores, gpu, classify(gpu));
    }

    static long totalMemoryMb() {
        try {
            var bean = ManagementFactory.getOperatingSystemMXBean();
            if (bean instanceof com.sun.management.OperatingSystemMXBean sun) {
                return sun.getTotalMemorySize() / (1024 * 1024);
            }
        } catch (RuntimeException | LinkageError e) {
            // Unknown below.
        }
        return -1;
    }

    static String fromLogs(List<Path> logs) {
        for (Path log : logs) {
            if (!Files.isRegularFile(log)) continue;
            try (BufferedReader in = Files.newBufferedReader(log, StandardCharsets.UTF_8)) {
                String line;
                int read = 0;
                while ((line = in.readLine()) != null && read++ < 20000) {
                    String gpu = gpuFromLogLine(line);
                    if (gpu != null) return gpu;
                }
            } catch (IOException | java.io.UncheckedIOException e) {
                // Try the next log.
            }
        }
        return null;
    }

    static String gpuFromLogLine(String line) {
        Matcher m = LOG_GPU.matcher(line);
        if (!m.find()) return null;
        String gpu = m.group(1).strip();
        return gpu.isEmpty() || gpu.contains("~~ERROR~~") ? null : gpu;
    }

    /** Asks the operating system for the graphics card names; null when it cannot tell. */
    static String probe(OsInfo os) {
        List<String> names = switch (os.family) {
            case WINDOWS -> run(List.of("powershell", "-NoProfile", "-NonInteractive", "-Command",
                    "Get-CimInstance Win32_VideoController | ForEach-Object { $_.Name }"), null);
            case OSX -> run(List.of("system_profiler", "SPDisplaysDataType"), "Chipset Model:");
            default -> {
                List<String> found = run(List.of("lspci"), null);
                List<String> gpus = new ArrayList<>();
                for (String l : found) {
                    if (l.contains("VGA") || l.contains("3D controller") || l.contains("Display controller")) {
                        int i = l.indexOf(": ");
                        gpus.add(i >= 0 ? l.substring(i + 2) : l);
                    }
                }
                yield gpus;
            }
        };
        // Laptops list the integrated chip first; the game normally runs on the strongest one.
        String best = null;
        for (String name : names) {
            if (name.isBlank()) continue;
            if (best == null || classify(name).ordinal() > classify(best).ordinal() && classify(name) != GpuTier.UNKNOWN) {
                best = name.strip();
            }
        }
        return best;
    }

    private static List<String> run(List<String> command, String prefix) {
        List<String> out = new ArrayList<>();
        try {
            Process p = new ProcessBuilder(command).redirectErrorStream(true).start();
            try (BufferedReader in = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = in.readLine()) != null && out.size() < 200) {
                    line = line.strip();
                    if (prefix == null) out.add(line);
                    else if (line.startsWith(prefix)) out.add(line.substring(prefix.length()).strip());
                }
            }
            if (!p.waitFor(8, TimeUnit.SECONDS)) p.destroyForcibly();
        } catch (IOException e) {
            // Tool missing: unknown.
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return out;
    }

    /** Rough class of a graphics card from its name. */
    public static GpuTier classify(String gpu) {
        if (gpu == null || gpu.isBlank()) return GpuTier.UNKNOWN;
        String g = gpu.toLowerCase(Locale.ROOT);
        if (g.contains("llvmpipe") || g.contains("softpipe") || g.contains("swiftshader") || g.contains("basic render")
                || g.contains("virtualbox") || g.contains("vmware svga")) return GpuTier.SOFTWARE;
        if (g.contains("nvidia") || g.contains("geforce") || g.contains("quadro") || g.contains("rtx")) {
            int rtx = model(g, "rtx\\s*a?(\\d{4})");
            // xx50 cards (RTX 3050, 4050) are entry level; the rest of the RTX line runs heavy shaders.
            if (rtx > 0) return rtx % 100 == 50 ? GpuTier.MIDRANGE : GpuTier.HIGH_END;
            if (model(g, "gtx\\s*(\\d{3,4})") > 0) return GpuTier.MIDRANGE;
            if (g.contains(" mx") || model(g, "\\bgt\\s*(\\d{3,4})") > 0) return GpuTier.INTEGRATED;
            return GpuTier.MIDRANGE;
        }
        if (g.contains("radeon") || g.contains("amd") || g.contains("ati ")) {
            int rx = model(g, "rx\\s*(\\d{3,4})");
            // RX 6700 and up are fast; the RX 9000 line moved the class digit: 9060 mid, 9070 fast.
            int tier = rx >= 9000 ? (rx / 10) % 10 : (rx / 100) % 10;
            if (rx >= 6000) return tier >= 7 ? GpuTier.HIGH_END : GpuTier.MIDRANGE;
            if (rx > 0 || g.contains("vega 56") || g.contains("vega 64")) return GpuTier.MIDRANGE;
            return GpuTier.INTEGRATED;
        }
        if (g.contains("intel")) {
            // Arc A/B cards are dedicated; "Intel Arc Graphics" without a model is the chip inside Core Ultra.
            if (g.matches(".*arc\\S*\\s*[ab]\\d{3}.*")) {
                return GpuTier.MIDRANGE;
            }
            return GpuTier.INTEGRATED;
        }
        if (g.contains("apple m")) {
            return g.contains("max") || g.contains("ultra") || g.contains("pro") ? GpuTier.MIDRANGE : GpuTier.INTEGRATED;
        }
        return GpuTier.UNKNOWN;
    }

    private static int model(String name, String regex) {
        Matcher m = Pattern.compile(regex).matcher(name);
        return m.find() ? Integer.parseInt(m.group(1)) : -1;
    }

    /** The preset this computer should start with. */
    public PerformancePreset recommendedPreset() {
        boolean lowMemory = memoryMb > 0 && memoryMb < 6 * 1024;
        return switch (tier) {
            case SOFTWARE, INTEGRATED -> lowMemory || tier == GpuTier.SOFTWARE || cores < 6
                    ? PerformancePreset.LOW : PerformancePreset.BALANCED;
            case MIDRANGE -> lowMemory ? PerformancePreset.LOW : PerformancePreset.BALANCED;
            case HIGH_END -> lowMemory ? PerformancePreset.BALANCED
                    : memoryMb >= 12 * 1024 || memoryMb < 0 ? PerformancePreset.HIGH : PerformancePreset.BALANCED;
            case UNKNOWN -> lowMemory ? PerformancePreset.LOW : PerformancePreset.BALANCED;
        };
    }

    /** The heaviest shader profile worth trying, or null when shaders would not run well at all. */
    public ShaderGrade maxShaderGrade() {
        return switch (tier) {
            case SOFTWARE -> null;
            case INTEGRATED -> ShaderGrade.LOW;
            case MIDRANGE -> ShaderGrade.MEDIUM;
            case HIGH_END -> ShaderGrade.HIGH;
            case UNKNOWN -> ShaderGrade.LOW;
        };
    }
}

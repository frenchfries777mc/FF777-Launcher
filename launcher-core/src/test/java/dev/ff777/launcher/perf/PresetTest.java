package dev.ff777.launcher.perf;

import dev.ff777.launcher.mods.ShaderGrade;
import dev.ff777.launcher.util.GameVersions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class PresetTest {
    static PresetApplier.GameInfo game(String version, Integer data, boolean presets) {
        return new PresetApplier.GameInfo(version, data, presets);
    }

    @Test
    void newestVersionsGetTheDetailedSettingsAndKeepEverythingElse() {
        OptionsFile o = OptionsFile.parse("""
                version:5023
                ao:true
                graphicsPreset:"fancy"
                cutoutLeaves:true
                renderClouds:"true"
                renderDistance:16
                key_key.attack:key.mouse.left
                lang:ko_kr
                """);
        PresetApplier.write(o, game("26.3", 5023, true), PerformancePreset.LOW);
        assertEquals("\"custom\"", o.get("graphicsPreset"));
        assertEquals("false", o.get("cutoutLeaves"));
        assertEquals("false", o.get("ao"));
        assertEquals("6", o.get("renderDistance"));
        assertEquals("5", o.get("simulationDistance"));
        assertEquals("\"false\"", o.get("renderClouds"), "quoting follows what the game wrote");
        assertEquals("3", o.get("weatherRadius"));
        assertEquals("key.mouse.left", o.get("key_key.attack"));
        assertEquals("ko_kr", o.get("lang"));
        assertFalse(o.has("graphicsMode"), "26.x has no graphicsMode");
        assertTrue(o.serialize().startsWith("version:5023\n"), "lines keep their order");
    }

    @Test
    void newFileFor1204StartsWithTheDataVersion() {
        OptionsFile o = OptionsFile.parse("");
        PresetApplier.write(o, game("1.20.4", 3700, false), PerformancePreset.BALANCED);
        assertEquals("3700", o.get("version"));
        assertTrue(o.serialize().startsWith("version:3700\n"));
        assertEquals("1", o.get("graphicsMode"));
        assertEquals("true", o.get("ao"));
        assertEquals("8", o.get("simulationDistance"));
        assertEquals("1.0", o.get("entityDistanceScaling"));
        assertFalse(o.has("renderClouds"), "formats that changed are only written over the game's own value");
        assertFalse(o.has("graphicsPreset"));
    }

    @Test
    void version1165UsesNumbersForSmoothLighting() {
        OptionsFile o = OptionsFile.parse("");
        PresetApplier.write(o, game("1.16.5", 2586, false), PerformancePreset.HIGH);
        assertEquals("2", o.get("ao"));
        assertEquals("1", o.get("graphicsMode"));
        assertFalse(o.has("simulationDistance"), "added in 1.18");
        assertEquals("2", o.get("biomeBlendRadius"));
    }

    @Test
    void version189UsesFancyGraphicsAndNoDataVersion() {
        OptionsFile o = OptionsFile.parse("renderClouds:fast\nfancyGraphics:true\n");
        PresetApplier.write(o, game("1.8.9", null, false), PerformancePreset.LOW);
        assertEquals("false", o.get("fancyGraphics"));
        assertEquals("0", o.get("ao"));
        assertEquals("false", o.get("renderClouds"));
        assertFalse(o.has("version"));
        assertFalse(o.has("biomeBlendRadius"));
        assertFalse(o.has("graphicsMode"));
    }

    @Test
    void fabulousStaysWhenThePresetWantsFancy() {
        OptionsFile o = OptionsFile.parse("graphicsMode:2\n");
        PresetApplier.write(o, game("1.20.4", 3700, false), PerformancePreset.HIGH);
        assertEquals("2", o.get("graphicsMode"));
        PresetApplier.write(o, game("1.20.4", 3700, false), PerformancePreset.LOW);
        assertEquals("0", o.get("graphicsMode"));
    }

    @Test
    void applyWritesSodiumOnlyWhereKeysExistAndLowTurnsShadersOff(@TempDir Path dir) throws Exception {
        Path config = Files.createDirectories(dir.resolve("config"));
        Files.writeString(config.resolve("sodium-options.json"), """
                {"quality":{"weather_quality":"DEFAULT","leaves_quality":"DEFAULT","enable_vignette":true},
                 "performance":{"use_entity_culling":false,"chunk_builder_threads":0}}""");
        PresetApplier.useShaderPack(dir, "BSL.zip");
        assertEquals("BSL.zip", PresetApplier.activeShaderPack(dir));

        PresetApplier.Result r = PresetApplier.apply(dir, game("1.20.4", 3700, false), PerformancePreset.LOW);
        assertTrue(r.createdOptions());
        assertTrue(r.sodiumChanged());
        assertTrue(r.shadersTurnedOff());
        assertNull(PresetApplier.activeShaderPack(dir));
        String sodium = Files.readString(config.resolve("sodium-options.json"));
        assertTrue(sodium.contains("\"weather_quality\": \"FAST\""));
        assertTrue(sodium.contains("\"use_entity_culling\": true"));
        assertFalse(sodium.contains("use_fog_occlusion"), "keys this Sodium version lacks are not added");
        assertEquals("6", OptionsFile.load(dir.resolve("options.txt")).get("renderDistance"));

        PresetApplier.Result again = PresetApplier.apply(dir, game("1.20.4", 3700, false), PerformancePreset.LOW);
        assertFalse(again.createdOptions());
        assertFalse(again.sodiumChanged());
        assertFalse(again.shadersTurnedOff(), "already off");
    }

    @Test
    void resourcePacksUseTheNamingOfTheVersion(@TempDir Path dir) throws Exception {
        PresetApplier.setResourcePack(dir, game("1.20.4", 3700, false), "Faithful.zip", true);
        assertEquals(List.of("file/Faithful.zip"), PresetApplier.resourcePacks(OptionsFile.load(dir.resolve("options.txt"))));
        assertTrue(PresetApplier.resourcePackOn(dir, "Faithful.zip"));
        PresetApplier.setResourcePack(dir, game("1.20.4", 3700, false), "Faithful.zip", false);
        assertFalse(PresetApplier.resourcePackOn(dir, "Faithful.zip"));

        Path old = Files.createDirectories(dir.resolve("old"));
        Files.writeString(old.resolve("options.txt"), "resourcePacks:[\"Sphax.zip\"]\n");
        PresetApplier.setResourcePack(old, game("1.8.9", null, false), "Faithful.zip", true);
        assertEquals(List.of("Sphax.zip", "Faithful.zip"), PresetApplier.resourcePacks(OptionsFile.load(old.resolve("options.txt"))));
    }

    @Test
    void gameInfoComesFromTheClientJar(@TempDir Path dir) throws Exception {
        Path jar = dir.resolve("26.3.jar");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(jar))) {
            zip.putNextEntry(new ZipEntry("version.json"));
            zip.write("{\"id\":\"26.3\",\"world_version\":5023}".getBytes(StandardCharsets.UTF_8));
            zip.putNextEntry(new ZipEntry("net/minecraft/client/GraphicsPreset.class"));
            zip.write(new byte[]{1});
        }
        PresetApplier.GameInfo info = PresetApplier.GameInfo.read("26.3", jar);
        assertEquals(5023, info.dataVersion());
        assertTrue(info.graphicsPresets());
        PresetApplier.GameInfo missing = PresetApplier.GameInfo.read("1.8.9", dir.resolve("nope.jar"));
        assertNull(missing.dataVersion());
        assertFalse(missing.graphicsPresets());
    }

    @Test
    void versionsCompareNumerically() {
        assertTrue(GameVersions.atLeast("1.20.4", "1.19"));
        assertTrue(GameVersions.atLeast("26.3", "1.20.4"));
        assertFalse(GameVersions.atLeast("1.8.9", "1.13"));
        assertTrue(GameVersions.atLeast("1.16.5", "1.16.5"));
        assertTrue(GameVersions.atLeast("24w14a", "1.20"), "snapshots count as newest");
        assertFalse(GameVersions.atLeast("1.16", "1.16.5"));
    }

    @Test
    void graphicsCardsAreClassified() {
        assertEquals(SystemInfo.GpuTier.SOFTWARE, SystemInfo.classify("llvmpipe (LLVM 20.1.2, 256 bits)"));
        assertEquals(SystemInfo.GpuTier.HIGH_END, SystemInfo.classify("NVIDIA GeForce RTX 4070/PCIe/SSE2"));
        assertEquals(SystemInfo.GpuTier.MIDRANGE, SystemInfo.classify("NVIDIA GeForce RTX 3050 Laptop GPU"));
        assertEquals(SystemInfo.GpuTier.MIDRANGE, SystemInfo.classify("NVIDIA GeForce GTX 1650"));
        assertEquals(SystemInfo.GpuTier.INTEGRATED, SystemInfo.classify("NVIDIA GeForce MX350"));
        assertEquals(SystemInfo.GpuTier.HIGH_END, SystemInfo.classify("AMD Radeon RX 6700 XT"));
        assertEquals(SystemInfo.GpuTier.MIDRANGE, SystemInfo.classify("AMD Radeon RX 6600"));
        assertEquals(SystemInfo.GpuTier.HIGH_END, SystemInfo.classify("AMD Radeon RX 9070 XT"));
        assertEquals(SystemInfo.GpuTier.INTEGRATED, SystemInfo.classify("AMD Radeon(TM) Graphics"));
        assertEquals(SystemInfo.GpuTier.INTEGRATED, SystemInfo.classify("Intel(R) Iris(R) Xe Graphics"));
        assertEquals(SystemInfo.GpuTier.MIDRANGE, SystemInfo.classify("Intel(R) Arc(TM) A750 Graphics"));
        assertEquals(SystemInfo.GpuTier.INTEGRATED, SystemInfo.classify("Intel(R) Arc(TM) Graphics"));
        assertEquals(SystemInfo.GpuTier.UNKNOWN, SystemInfo.classify(null));
    }

    @Test
    void recommendationsFollowTheHardware() {
        assertEquals(PerformancePreset.LOW, new SystemInfo(16384, 8, "llvmpipe", SystemInfo.GpuTier.SOFTWARE).recommendedPreset());
        assertEquals(PerformancePreset.HIGH, new SystemInfo(32768, 12, "RTX 4070", SystemInfo.GpuTier.HIGH_END).recommendedPreset());
        assertEquals(PerformancePreset.BALANCED, new SystemInfo(8192, 8, "RTX 4070", SystemInfo.GpuTier.HIGH_END).recommendedPreset());
        assertEquals(PerformancePreset.LOW, new SystemInfo(4096, 8, "GTX 1650", SystemInfo.GpuTier.MIDRANGE).recommendedPreset());
        assertNull(new SystemInfo(16384, 8, "llvmpipe", SystemInfo.GpuTier.SOFTWARE).maxShaderGrade());
        assertEquals(ShaderGrade.MEDIUM, new SystemInfo(16384, 8, "GTX 1650", SystemInfo.GpuTier.MIDRANGE).maxShaderGrade());
    }

    @Test
    void gpuIsReadFromGameLogs(@TempDir Path dir) throws Exception {
        assertEquals("llvmpipe (LLVM 20.1.2, 256 bits)", SystemInfo.gpuFromLogLine(
                "[11:22:40] [Render thread/INFO]: OpenGL Renderer: llvmpipe (LLVM 20.1.2, 256 bits)"));
        assertEquals("NVIDIA GeForce RTX 4070/PCIe/SSE2", SystemInfo.gpuFromLogLine(
                "[11:22:39] [Render thread/INFO]: GPU: NVIDIA GeForce RTX 4070/PCIe/SSE2 (OpenGL 4.6.0 NVIDIA 560.94)"));
        assertNull(SystemInfo.gpuFromLogLine("[main/INFO]: Loading 57 mods"));
        Path log = dir.resolve("latest.log");
        try (OutputStream out = Files.newOutputStream(log)) {
            out.write("a\n[Render thread/INFO]: OpenGL Renderer: AMD Radeon RX 6600 (radeonsi, navi23)\n".getBytes(StandardCharsets.UTF_8));
        }
        assertEquals("AMD Radeon RX 6600 (radeonsi, navi23)", SystemInfo.fromLogs(List.of(dir.resolve("missing.log"), log)));
    }
}

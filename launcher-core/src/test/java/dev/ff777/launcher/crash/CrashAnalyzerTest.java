package dev.ff777.launcher.crash;

import dev.ff777.launcher.crash.CrashReport.ActionType;
import dev.ff777.launcher.crash.CrashReport.Finding;
import dev.ff777.launcher.crash.CrashReport.Kind;
import dev.ff777.launcher.mods.ModMetadata;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CrashAnalyzerTest {
    static ModMetadata mod(String id, String name, String version, List<String> mixins, String... packages) {
        return new ModMetadata(id, name, version, mixins, Set.of(packages), List.of());
    }

    static Map<String, ModMetadata> mods() {
        Map<String, ModMetadata> m = new LinkedHashMap<>();
        m.put("sodium-fabric-0.5.8.jar", mod("sodium", "Sodium", "0.5.8", List.of("sodium.mixins.json"), "me.jellysquid.mods.sodium"));
        m.put("iris-1.6.4.jar", mod("iris", "Iris", "1.6.4", List.of("mixins.iris.json"), "net.coderbot.iris.mixin", "net.irisshaders.iris.api"));
        m.put("coolmod-2.0.jar", mod("coolmod", "Cool Mod", "2.0", List.of("coolmod.mixins.json"), "com.example.cool"));
        m.put("fabric-api-0.92.jar", mod("fabric-api", "Fabric API", "0.92", List.of(), "net.fabricmc.fabric.impl"));
        return m;
    }

    static List<Finding> run(String log, String crash, String hsErr, int code) {
        return CrashAnalyzer.analyze(new CrashAnalyzer.Input(log, crash, hsErr, mods(), code, 2048));
    }

    static boolean has(Finding f, ActionType type, String target) {
        return f.actions().stream().anyMatch(a -> a.type() == type && (target == null || target.equals(a.target())));
    }

    @Test
    void missingDependencyNamesBothModsAndOffersInstall() {
        String log = """
                [main/ERROR]: Incompatible mods found!
                net.fabricmc.loader.impl.FormattedException: Some of your mods are incompatible with the game or each other!
                A potential solution has been determined, this may resolve your problem:
                \t - Install fabric-api, any version.
                More details:
                \t - Mod 'Cool Mod' (coolmod) 2.0 requires any version of fabric-api, which is missing!
                """;
        List<Finding> f = run(log, "", "", 1);
        assertEquals(Kind.MISSING_DEPENDENCY, f.get(0).kind());
        assertEquals("coolmod", f.get(0).mods().get(0).id());
        assertEquals("coolmod-2.0.jar", f.get(0).mods().get(0).fileName());
        assertEquals("fabric-api", f.get(0).mods().get(1).id());
        assertTrue(has(f.get(0), ActionType.INSTALL_MOD, "fabric-api"));
        assertTrue(has(f.get(0), ActionType.DISABLE_MOD, "coolmod-2.0.jar"));
        assertEquals(1, f.size(), "the install hint for the same dependency is not repeated");
    }

    @Test
    void wrongVersionOfAnotherModIsAnIncompatibility() {
        String log = "\t - Mod 'Iris' (iris) 1.6.4 requires version 0.4.x of mod 'Sodium' (sodium), but only the wrong version is present: 0.5.8!";
        Finding f = run(log, "", "", 1).get(0);
        assertEquals(Kind.INCOMPATIBLE_MODS, f.kind());
        assertEquals(List.of("iris", "sodium"), f.mods().stream().map(CrashReport.Mod::id).toList());
        assertTrue(has(f, ActionType.UPDATE_MODS, null));
        assertTrue(has(f, ActionType.DISABLE_MOD, "iris-1.6.4.jar"));
    }

    @Test
    void modForAnotherMinecraftVersionAndNewerJava() {
        String log = """
                \t - Mod 'Cool Mod' (coolmod) 2.0 requires version 1.21 of 'Minecraft' (minecraft), but only the wrong version is present: 1.20.4!
                \t - Mod 'Iris' (iris) 1.6.4 requires version 21 or later of 'Java' (java), but only the wrong version is present: 17!
                """;
        List<Finding> f = run(log, "", "", 1);
        assertEquals(Kind.WRONG_MINECRAFT_VERSION, f.get(0).kind());
        assertEquals(Kind.JAVA_VERSION, f.get(1).kind());
        assertTrue(has(f.get(1), ActionType.DISABLE_MOD, "iris-1.6.4.jar"));
    }

    @Test
    void modForAnotherMinecraftIsTheOnlyCauseShown() {
        // What Fabric 0.20 printed for a Sodium jar of Minecraft 26.3 put into a 1.20.4 instance.
        String log = """
                	 - Replace mod 'Sodium' (sodium) 0.5.8 with version 0.5.8 or version 0.5.11.
                More details:
                	 - Mod 'Iris' (iris) 1.6.4 requires version 0.5.8 or version 0.5.11 of mod 'Sodium' (sodium), but only the wrong version is present: 0.9.3+mc26.3!
                	 - Mod 'Sodium' (sodium) 0.5.8 requires any 26.3.x version of 'Minecraft' (minecraft), but only the wrong version is present: 1.20.4!
                	 - Mod 'Sodium' (sodium) 0.5.8 is incompatible with version 1.12.0 or earlier of mod 'Iris' (iris), yet a conflicting version is present: 1.6.4!
                	 - Mod 'Sodium' (sodium) 0.5.8 is incompatible with any version before 0.145.1 of mod 'Fabric API' (fabric-api), yet a conflicting version is present: 0.92!
                	 - Mod 'Fabric Renderer API (v1)' (fabric-renderer-api-v1) 17.0.14 requires version 26.1-rc.2 or later of 'Minecraft' (minecraft), but only the wrong version is present: 1.20.4!
                """;
        List<Finding> f = run(log, "", "", 1);
        assertEquals(1, f.size(), f.toString());
        assertEquals(Kind.WRONG_MINECRAFT_VERSION, f.get(0).kind());
        assertEquals("sodium", f.get(0).mods().get(0).id());
        assertTrue(has(f.get(0), ActionType.DISABLE_MOD, "sodium-fabric-0.5.8.jar"));
        assertTrue(has(f.get(0), ActionType.UPDATE_MODS, null));
    }

    @Test
    void breaksRuleOffersToDisableEitherMod() {
        String log = " - Mod 'Cool Mod' (coolmod) 2.0 is incompatible with any version of mod 'Sodium' (sodium), but the mod is present!";
        Finding f = run(log, "", "", 1).get(0);
        assertEquals(Kind.INCOMPATIBLE_MODS, f.kind());
        assertTrue(has(f, ActionType.DISABLE_MOD, "coolmod-2.0.jar"));
        assertTrue(has(f, ActionType.DISABLE_MOD, "sodium-fabric-0.5.8.jar"));
    }

    @Test
    void duplicateJarsAreFoundFromTheFilesThemselves() {
        Map<String, ModMetadata> m = mods();
        m.put("sodium-fabric-0.5.3.jar", mod("sodium", "Sodium", "0.5.3", List.of(), "me.jellysquid.mods.sodium"));
        List<Finding> f = CrashAnalyzer.analyze(new CrashAnalyzer.Input("some unrelated log", "", "", m, 1, null));
        assertEquals(Kind.DUPLICATE_MOD, f.get(0).kind());
        assertEquals(2, f.get(0).mods().size());
        assertTrue(has(f.get(0), ActionType.DISABLE_MOD, "sodium-fabric-0.5.3.jar"));
        assertFalse(has(f.get(0), ActionType.DISABLE_MOD, "sodium-fabric-0.5.8.jar"), "one copy stays");
    }

    @Test
    void mixinFailureIsTracedToItsConfigsMod() {
        String log = """
                [main/WARN]: @Mixin target foo.Bar was not found sodium.mixins.json:Something from mod sodium
                [Render thread/ERROR]: Mixin apply failed coolmod.mixins.json:client.TitleMixin -> net.minecraft.class_442: org.spongepowered.asm.mixin.injection.throwables.InvalidInjectionException Critical injection failure
                org.spongepowered.asm.mixin.transformer.throwables.MixinTransformerError: An unexpected critical error was encountered
                """;
        Finding f = run(log, "", "", 1).get(0);
        assertEquals(Kind.MIXIN_FAILURE, f.kind());
        assertEquals("coolmod", f.mods().get(0).id(), "the warning before the error does not count");
        assertEquals(1, f.mods().size());
        assertTrue(has(f, ActionType.DISABLE_MOD, "coolmod-2.0.jar"));
    }

    @Test
    void stackFramesAndMixinHandlersPointAtTheMod() {
        String crash = """
                ---- Minecraft Crash Report ----
                Description: Rendering screen

                java.lang.NullPointerException: Cannot invoke "Object.toString()" because "x" is null
                \tat com.example.cool.render.Overlay.draw(Overlay.java:42)
                \tat net.minecraft.class_329.handler$zza000$coolmod$onRender(class_329.java:9000)
                \tat net.minecraft.class_329.method_1753(class_329.java:120)
                \tat net.fabricmc.fabric.impl.client.rendering.Foo.bar(Foo.java:1)
                """;
        Finding f = run("", crash, "", -1).get(0);
        assertEquals(Kind.MOD_ERROR, f.kind());
        assertEquals("coolmod", f.mods().get(0).id());
        assertEquals(1, f.mods().size(), "Fabric API is never blamed");
        assertTrue(f.evidence().startsWith("java.lang.NullPointerException"));
    }

    @Test
    void outOfMemoryOffersMoreMemory() {
        Finding f = run("java.lang.OutOfMemoryError: Java heap space", "", "", 1).get(0);
        assertEquals(Kind.OUT_OF_MEMORY, f.kind());
        assertTrue(has(f, ActionType.MORE_MEMORY, "4096"));
    }

    @Test
    void driverCrashNamesTheVendor() {
        String hsErr = """
                # A fatal error has been detected by the Java Runtime Environment:
                #  EXCEPTION_ACCESS_VIOLATION (0xc0000005) at pc=0x00007ffb, pid=1234, tid=5678
                # Problematic frame:
                # C  [atio6axx.dll+0x1b2c3]
                """;
        Finding f = run("", "", hsErr, -1073741819).get(0);
        assertEquals(Kind.GRAPHICS_DRIVER, f.kind());
        assertTrue(has(f, ActionType.DRIVER_PAGE, "https://www.amd.com/en/support/download/drivers.html"));
        assertTrue(has(f, ActionType.LOW_PRESET, null));

        Finding glfw = run("[Render thread/ERROR]: GLFW error 65542: WGL: The driver does not appear to support OpenGL", "", "", 1).get(0);
        assertEquals(Kind.GRAPHICS_DRIVER, glfw.kind());
    }

    /** What 26.3 printed when it could not open a window here; "configuration" must not read as an AMD driver. */
    @Test
    void windowFailureWithoutAKnownVendorOffersNoDriverLink() {
        String log = """
                [main/INFO]: Loaded configuration file for Sodium: 37 options available
                [Render thread/INFO]: OpenGL Renderer: llvmpipe (LLVM 20.1.2, 256 bits)
                [Render thread/ERROR]: Failed to create backend OpenGL
                com.mojang.renderpearl.api.device.BackendCreationException: Failed to create window for OpenGL context: Couldn't find matching GLX visual
                """;
        Finding f = run(log, "", "", 1).get(0);
        assertEquals(Kind.GRAPHICS_DRIVER, f.kind());
        assertFalse(has(f, ActionType.DRIVER_PAGE, null));
        assertTrue(has(f, ActionType.LOW_PRESET, null));
        assertTrue(f.evidence().contains("GLX visual"));
        Finding nvidia = run("[Render thread/INFO]: OpenGL Renderer: NVIDIA GeForce RTX 3060/PCIe/SSE2\nGLFW error 65543: no context", "", "", 1).get(0);
        assertTrue(has(nvidia, ActionType.DRIVER_PAGE, "https://www.nvidia.com/Download/index.aspx"));
    }

    @Test
    void shaderErrorOffersToTurnShadersOff() {
        String log = """
                [Render thread/ERROR]: Failed to load shaderpack! Falling back to vanilla shaders
                java.lang.RuntimeException: Shader compilation failed
                \tat net.irisshaders.iris.gl.shader.ShaderCompileException.<init>(ShaderCompileException.java:10)
                """;
        Finding f = run(log, "", "", 1).get(0);
        assertEquals(Kind.SHADER_ERROR, f.kind());
        assertTrue(has(f, ActionType.DISABLE_SHADERS, null));
    }

    /** The crash report Minecraft 1.16.5 wrote when its native libraries were missing (from the M2 tests). */
    @Test
    void missingNativeLibraryAsksForARepair() {
        String crash = """
                ---- Minecraft Crash Report ----
                // Shall we play a game?

                Time: 12/6/26 11:27 AM
                Description: Initializing game

                java.lang.ExceptionInInitializerError
                \tat net.minecraft.class_315.<init>(class_315.java:146)
                \tat net.minecraft.class_310.<init>(class_310.java:440)
                Caused by: java.lang.RuntimeException: java.lang.UnsatisfiedLinkError: Failed to locate library: liblwjgl.so
                \tat net.minecraft.class_3675.<clinit>(class_3675.java:46)
                Caused by: java.lang.UnsatisfiedLinkError: Failed to locate library: liblwjgl.so
                \tat org.lwjgl.system.Library.loadSystem(Library.java:147)

                -- System Details --
                \tFabric Mods:\s
                \t\tiris: Iris 1.4.5
                \t\tsodium: Sodium 0.2.0+build.4
                \tLaunched Version: fabric-loader-0.20.1-1.16.5
                """;
        List<Finding> f = run("", crash, "", -1);
        assertEquals(Kind.BROKEN_FILES, f.get(0).kind());
        assertTrue(has(f.get(0), ActionType.REPAIR, null));
        assertEquals(1, f.size());
    }

    @Test
    void unknownCrashShowsTheDescription() {
        String crash = "Description: Ticking entity\n\njava.lang.IllegalStateException: Something odd\n\tat net.minecraft.class_1.a(class_1.java:1)\n";
        Finding f = run("", crash, "", -1).get(0);
        assertEquals(Kind.UNKNOWN, f.kind());
        assertEquals("Ticking entity: java.lang.IllegalStateException: Something odd", f.evidence());
    }

    @Test
    void modIdsMapToModrinthProjects() {
        assertEquals("fabric-api", CrashAnalyzer.modrinthProject("fabric-rendering-v1"));
        assertEquals("fabric-api", CrashAnalyzer.modrinthProject("fabric"));
        assertEquals("cloth-config", CrashAnalyzer.modrinthProject("cloth-config"));
        assertNull(CrashAnalyzer.modrinthProject("minecraft"));
        assertNull(CrashAnalyzer.modrinthProject("Weird Id!"));
    }

    @Test
    void collectsOnlyFilesWrittenSinceTheLaunch(@TempDir Path dir) throws Exception {
        Path reports = Files.createDirectories(dir.resolve("crash-reports"));
        Path old = Files.writeString(reports.resolve("crash-old-client.txt"), "Description: old\n\njava.lang.Error: old\n");
        Files.setLastModifiedTime(old, FileTime.fromMillis(1000));
        Files.createDirectories(dir.resolve("logs"));
        Files.writeString(dir.resolve("logs/latest.log"), "java.lang.OutOfMemoryError: Java heap space\n");
        long start = System.currentTimeMillis() - 1000;
        CrashReport report = CrashAnalyzer.analyze(dir, start, List.of("[FF777] starting"), 1, 3072);
        assertNull(report.crashReport(), "a crash report from an earlier run is ignored");
        assertEquals(Kind.OUT_OF_MEMORY, report.findings().get(0).kind());
        assertTrue(report.hasFindings());
        assertEquals("5120", report.findings().get(0).actions().get(0).target());
    }
}

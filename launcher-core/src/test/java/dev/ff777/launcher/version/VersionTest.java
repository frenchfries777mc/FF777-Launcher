package dev.ff777.launcher.version;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.ff777.launcher.util.OsInfo;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VersionTest {
    static final OsInfo LINUX = new OsInfo(OsInfo.Family.LINUX, "amd64", "6.1.0");
    static final OsInfo WIN10 = new OsInfo(OsInfo.Family.WINDOWS, "amd64", "10.0");
    static final OsInfo WIN_OLD = new OsInfo(OsInfo.Family.WINDOWS, "amd64", "6.1");
    static final OsInfo MAC = new OsInfo(OsInfo.Family.OSX, "aarch64", "14.2");

    static JsonArray rules(String json) {
        return JsonParser.parseString(json).getAsJsonArray();
    }

    @Test
    void noRulesMeansAllowed() {
        assertTrue(Rules.allowed(null, RuleContext.of(LINUX)));
        assertTrue(Rules.allowed(new JsonArray(), RuleContext.of(LINUX)));
    }

    @Test
    void lastMatchingRuleWins() {
        JsonArray notOnMac = rules("[{\"action\":\"allow\"},{\"action\":\"disallow\",\"os\":{\"name\":\"osx\"}}]");
        assertTrue(Rules.allowed(notOnMac, RuleContext.of(LINUX)));
        assertFalse(Rules.allowed(notOnMac, RuleContext.of(MAC)));
        JsonArray onlyLinux = rules("[{\"action\":\"allow\",\"os\":{\"name\":\"linux\"}}]");
        assertTrue(Rules.allowed(onlyLinux, RuleContext.of(LINUX)));
        assertFalse(Rules.allowed(onlyLinux, RuleContext.of(WIN10)));
    }

    @Test
    void osVersionRegexAndArch() {
        JsonArray oldMac = rules("[{\"action\":\"allow\",\"os\":{\"name\":\"osx\",\"version\":\"^10\\\\.5\\\\.\\\\d$\"}}]");
        assertFalse(Rules.allowed(oldMac, RuleContext.of(MAC)));
        assertTrue(Rules.allowed(oldMac, RuleContext.of(new OsInfo(OsInfo.Family.OSX, "x86_64", "10.5.8"))));
        JsonArray x86 = rules("[{\"action\":\"allow\",\"os\":{\"arch\":\"x86\"}}]");
        assertFalse(Rules.allowed(x86, RuleContext.of(LINUX)));
        assertTrue(Rules.allowed(x86, RuleContext.of(new OsInfo(OsInfo.Family.WINDOWS, "x86", "10.0"))));
    }

    @Test
    void windowsVersionRangeFrom26x() {
        JsonArray zgc = rules("[{\"action\":\"allow\",\"os\":{\"name\":\"linux\"}},"
                + "{\"action\":\"allow\",\"os\":{\"name\":\"windows\",\"versionRange\":{\"min\":\"10.0.17134\"}}}]");
        JsonArray g1 = rules("[{\"action\":\"allow\",\"os\":{\"name\":\"windows\",\"versionRange\":{\"max\":\"10.0.17134\"}}}]");
        // Java reports "10.0" without a build number: treated as a current build.
        assertTrue(Rules.allowed(zgc, RuleContext.of(WIN10)));
        assertFalse(Rules.allowed(g1, RuleContext.of(WIN10)));
        assertFalse(Rules.allowed(zgc, RuleContext.of(WIN_OLD)));
        assertTrue(Rules.allowed(g1, RuleContext.of(WIN_OLD)));
        assertTrue(Rules.allowed(zgc, RuleContext.of(LINUX)));
        assertEquals(0, Rules.compareVersions("10.0.17134", "10.0.17134"));
        assertTrue(Rules.compareVersions("10.0.17000", "10.0.17134") < 0);
    }

    @Test
    void features() {
        JsonArray demo = rules("[{\"action\":\"allow\",\"features\":{\"is_demo_user\":true}}]");
        assertFalse(Rules.allowed(demo, RuleContext.of(LINUX)));
        assertTrue(Rules.allowed(demo, new RuleContext(LINUX, Set.of("is_demo_user"))));
    }

    @Test
    void mavenPaths() {
        assertEquals("org/lwjgl/lwjgl/3.4.3/lwjgl-3.4.3-natives-linux.jar",
                MavenCoordinate.parse("org.lwjgl:lwjgl:3.4.3:natives-linux").path());
        assertEquals("net/fabricmc/fabric-loader/0.20.1/fabric-loader-0.20.1.jar",
                MavenCoordinate.parse("net.fabricmc:fabric-loader:0.20.1").path());
        assertEquals("a/b/c/1/c-1.zip", MavenCoordinate.parse("a.b:c:1@zip").path());
        assertEquals("org.lwjgl:lwjgl:natives-linux", MavenCoordinate.parse("org.lwjgl:lwjgl:3.4.3:natives-linux").key());
        assertThrows(IllegalArgumentException.class, () -> MavenCoordinate.parse("a:../../etc:1"));
        assertThrows(IllegalArgumentException.class, () -> MavenCoordinate.parse("onlyone"));
    }

    @Test
    void nativesWithArchPlaceholder() {
        JsonObject lib = JsonParser.parseString("{\"name\":\"tv.twitch:twitch-platform:6.5\",\"natives\":{\"windows\":\"natives-windows-${arch}\"},"
                + "\"downloads\":{\"classifiers\":{\"natives-windows-64\":{\"path\":\"tv/twitch/x-64.jar\",\"url\":\"https://x/64\",\"sha1\":\"ab\",\"size\":3}}}}").getAsJsonObject();
        Library library = new Library(lib);
        assertNull(library.artifact(), "natives-only entries are not on the classpath");
        Artifact a = library.nativeArtifact(WIN10);
        assertEquals("tv/twitch/x-64.jar", a.path());
        assertEquals("https://x/64", a.url());
        assertNull(library.nativeArtifact(LINUX));
    }

    @Test
    void mavenStyleLibraryUsesRepositoryUrl() {
        Library lib = new Library(JsonParser.parseString(
                "{\"name\":\"net.fabricmc:sponge-mixin:0.15.5\",\"url\":\"https://maven.fabricmc.net\",\"sha1\":\"abc\"}").getAsJsonObject());
        Artifact a = lib.artifact();
        assertEquals("https://maven.fabricmc.net/net/fabricmc/sponge-mixin/0.15.5/sponge-mixin-0.15.5.jar", a.url());
        assertEquals("abc", a.sha1());
        Library mojang = new Library(JsonParser.parseString("{\"name\":\"com.mojang:x:1\"}").getAsJsonObject());
        assertTrue(mojang.artifact().url().startsWith(Library.MOJANG_LIBRARIES));
    }

    @Test
    void mergeLegacyFabricOnVanilla() {
        JsonObject vanilla = JsonParser.parseString("{\"id\":\"1.8.9\",\"type\":\"release\",\"mainClass\":\"net.minecraft.client.main.Main\","
                + "\"minecraftArguments\":\"--username ${auth_player_name} --version ${version_name}\","
                + "\"assetIndex\":{\"id\":\"1.8\",\"url\":\"u\",\"sha1\":\"s\"},\"assets\":\"1.8\","
                + "\"javaVersion\":{\"component\":\"jre-legacy\",\"majorVersion\":8},"
                + "\"downloads\":{\"client\":{\"url\":\"c\",\"sha1\":\"d\"}},"
                + "\"libraries\":["
                + "{\"name\":\"org.lwjgl.lwjgl:lwjgl:2.9.4-nightly\",\"rules\":[{\"action\":\"allow\"},{\"action\":\"disallow\",\"os\":{\"name\":\"osx\"}}]},"
                + "{\"name\":\"org.lwjgl.lwjgl:lwjgl:2.9.2-nightly\",\"rules\":[{\"action\":\"allow\",\"os\":{\"name\":\"osx\"}}]},"
                + "{\"name\":\"com.google.guava:guava:17.0\"}]}").getAsJsonObject();
        JsonObject fabric = JsonParser.parseString("{\"id\":\"fabric-loader-0.20.1-1.8.9\",\"inheritsFrom\":\"1.8.9\","
                + "\"mainClass\":\"net.fabricmc.loader.impl.launch.knot.KnotClient\","
                + "\"libraries\":[{\"name\":\"org.lwjgl.lwjgl:lwjgl:2.9.4+legacyfabric.18\",\"url\":\"https://maven.legacyfabric.net/\"},"
                + "{\"name\":\"net.fabricmc:fabric-loader:0.20.1\",\"url\":\"https://maven.fabricmc.net/\"}]}").getAsJsonObject();

        ResolvedVersion v = VersionResolver.merge("fabric-loader-0.20.1-1.8.9", List.of(fabric, vanilla), RuleContext.of(LINUX));
        assertEquals("1.8.9", v.rootId);
        assertEquals("net.fabricmc.loader.impl.launch.knot.KnotClient", v.mainClass);
        assertFalse(v.modernArguments());
        assertEquals("1.8", v.assets);
        assertEquals("jre-legacy", v.javaComponent());
        assertNotNull(v.clientDownload);
        List<String> names = v.libraries.stream().map(Library::name).toList();
        assertEquals(List.of("org.lwjgl.lwjgl:lwjgl:2.9.4+legacyfabric.18", "net.fabricmc:fabric-loader:0.20.1",
                "com.google.guava:guava:17.0"), names, "the loader's LWJGL replaces vanilla's");
    }

    @Test
    void keepsSameNameTwiceWithinOneFile() {
        // 1.16.5 lists org.lwjgl:lwjgl:3.2.2 once for the jar and once for its natives.
        JsonObject vanilla = JsonParser.parseString("{\"id\":\"1.16.5\",\"mainClass\":\"M\",\"arguments\":{},\"libraries\":["
                + "{\"name\":\"org.lwjgl:lwjgl:3.2.2\",\"downloads\":{\"artifact\":{\"path\":\"l.jar\",\"url\":\"u\"}}},"
                + "{\"name\":\"org.lwjgl:lwjgl:3.2.2\",\"natives\":{\"linux\":\"natives-linux\"},\"downloads\":{\"artifact\":{\"path\":\"l.jar\",\"url\":\"u\"},"
                + "\"classifiers\":{\"natives-linux\":{\"path\":\"l-natives.jar\",\"url\":\"n\"}}}}]}").getAsJsonObject();
        ResolvedVersion v = VersionResolver.merge("1.16.5", List.of(vanilla), RuleContext.of(LINUX));
        assertEquals(2, v.libraries.size());
        assertEquals("l-natives.jar", v.libraries.get(1).nativeArtifact(LINUX).path());
    }

    @Test
    void mergeModernArgumentsRootFirst() {
        JsonObject vanilla = JsonParser.parseString("{\"id\":\"26.3\",\"mainClass\":\"M\",\"arguments\":{\"game\":[\"--username\"],"
                + "\"jvm\":[\"-cp\",\"${classpath}\"],\"default-user-jvm\":[{\"value\":[\"-Xmx4G\"]}]},\"libraries\":[]}").getAsJsonObject();
        JsonObject fabric = JsonParser.parseString("{\"id\":\"f\",\"inheritsFrom\":\"26.3\",\"mainClass\":\"K\","
                + "\"arguments\":{\"game\":[],\"jvm\":[\"-DFabricMcEmu= net.minecraft.client.main.Main \"]},\"libraries\":[]}").getAsJsonObject();
        ResolvedVersion v = VersionResolver.merge("f", List.of(fabric, vanilla), RuleContext.of(LINUX));
        assertTrue(v.modernArguments());
        assertEquals(3, v.jvmArguments.size());
        assertEquals("-cp", v.jvmArguments.get(0).getAsString());
        assertEquals(1, v.defaultUserJvm.size());
        assertEquals("K", v.mainClass);
    }

    @Test
    void rejectsBadVersionIds() {
        assertThrows(IllegalArgumentException.class, () -> VersionResolver.checkId("../x"));
        assertThrows(IllegalArgumentException.class, () -> VersionResolver.checkId(".."));
        VersionResolver.checkId("fabric-loader-0.20.1-26.3");
    }

    @Test
    void runtimePlatforms() {
        assertEquals("linux", LINUX.runtimePlatform());
        assertEquals("windows-x64", WIN10.runtimePlatform());
        assertEquals("mac-os-arm64", MAC.runtimePlatform());
        assertNull(new OsInfo(OsInfo.Family.LINUX, "aarch64", "6").runtimePlatform());
        assertEquals("windows-arm64", new OsInfo(OsInfo.Family.WINDOWS, "aarch64", "10.0").runtimePlatform());
    }
}

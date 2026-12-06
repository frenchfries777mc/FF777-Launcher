package dev.ff777.launcher.launch;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import dev.ff777.launcher.util.OsInfo;
import dev.ff777.launcher.util.SafePaths;
import dev.ff777.launcher.version.RuleContext;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LaunchTest {
    static final OsInfo LINUX = new OsInfo(OsInfo.Family.LINUX, "amd64", "6.1.0");

    static List<JsonElement> args(String json) {
        List<JsonElement> out = new ArrayList<>();
        JsonParser.parseString(json).getAsJsonArray().forEach(out::add);
        return out;
    }

    @Test
    void offlineUuidMatchesVanillaServers() {
        Account a = Account.offline("Notch");
        assertEquals("b50ad385-829d-3141-a216-7e7d7539ba7f", a.uuid().toString());
        assertEquals("b50ad385829d3141a2167e7d7539ba7f", a.uuidString());
        assertThrows(IllegalArgumentException.class, () -> Account.offline("x"));
        assertThrows(IllegalArgumentException.class, () -> Account.offline("bad name"));
    }

    @Test
    void evaluatesRuleGuardedArguments() {
        List<JsonElement> game = args("[\"--username\",\"${auth_player_name}\","
                + "{\"rules\":[{\"action\":\"allow\",\"features\":{\"is_demo_user\":true}}],\"value\":\"--demo\"},"
                + "{\"rules\":[{\"action\":\"allow\",\"features\":{\"is_quick_play_multiplayer\":true}}],\"value\":[\"--quickPlayMultiplayer\",\"${quickPlayMultiplayer}\"]}]");
        assertEquals(List.of("--username", "${auth_player_name}"), Arguments.evaluate(game, RuleContext.of(LINUX)));
        assertEquals(List.of("--username", "${auth_player_name}", "--quickPlayMultiplayer", "${quickPlayMultiplayer}"),
                Arguments.evaluate(game, new RuleContext(LINUX, Set.of("is_quick_play_multiplayer"))));
        assertTrue(Arguments.mentionsFeature(game, "is_quick_play_multiplayer"));
        assertFalse(Arguments.mentionsFeature(game, "has_custom_resolution"));
    }

    @Test
    void substitutesPlaceholders() {
        Map<String, String> values = Map.of("natives_directory", "/n", "path", "C:\\x$1");
        assertEquals("-Djava.library.path=/n/java", Arguments.substitute("-Djava.library.path=${natives_directory}/java", values));
        assertEquals("${unknown}", Arguments.substitute("${unknown}", values));
        assertEquals("C:\\x$1", Arguments.substitute("${path}", values), "replacement text is taken literally");
        assertEquals(List.of("a", "b", "c"), Arguments.splitLegacy("  a b   c "));
    }

    @Test
    void redactsAccessToken() {
        LaunchCommand c = new LaunchCommand(List.of("java", "--accessToken", "secret-token"), Paths.get("."), "secret-token");
        assertFalse(c.toString().contains("secret-token"));
        assertEquals("secret-token", c.command().get(2));
    }

    @Test
    void formatsLog4jXmlEvents() {
        GameLogFormatter f = new GameLogFormatter();
        assertEquals(List.of("plain line"), f.accept("plain line"));
        assertTrue(f.accept("<log4j:Event logger=\"net.minecraft.client.Minecraft\" timestamp=\"0\" level=\"INFO\" thread=\"Render thread\">").isEmpty());
        assertTrue(f.accept("  <log4j:Message><![CDATA[Setting user: Dev]]></log4j:Message>").isEmpty());
        List<String> out = f.accept("</log4j:Event>");
        assertEquals(1, out.size());
        assertTrue(out.get(0).endsWith("[Render thread/INFO] (Minecraft) Setting user: Dev"), out.get(0));
    }

    @Test
    void blocksPathsEscapingTheirFolder() throws IOException {
        Path base = Paths.get("/tmp/ff777-base");
        assertEquals(base.resolve("a/b.txt"), SafePaths.resolveInside(base, "a/b.txt"));
        assertThrows(IOException.class, () -> SafePaths.resolveInside(base, "../evil"));
        assertThrows(IOException.class, () -> SafePaths.resolveInside(base, "a/../../evil"));
        assertThrows(IOException.class, () -> SafePaths.resolveInside(base, "/etc/passwd"));
        assertThrows(IOException.class, () -> SafePaths.resolveInside(base, "C:\\Windows\\x"));
        assertThrows(IOException.class, () -> SafePaths.fileName("../mod.jar"));
        assertEquals("sodium.jar", SafePaths.fileName("sodium.jar"));
    }
}

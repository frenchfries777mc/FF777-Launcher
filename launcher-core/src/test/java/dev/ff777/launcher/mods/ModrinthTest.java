package dev.ff777.launcher.mods;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ModrinthTest {
    static String version(String id, String type) {
        return "{\"id\":\"" + id + "\",\"project_id\":\"P\",\"version_number\":\"" + id + "\",\"version_type\":\"" + type + "\","
                + "\"files\":[{\"filename\":\"other.jar\",\"url\":\"https://cdn/o\",\"primary\":false,\"hashes\":{}},"
                + "{\"filename\":\"" + id + ".jar\",\"url\":\"https://cdn/" + id + "\",\"primary\":true,\"size\":10,"
                + "\"hashes\":{\"sha512\":\"AB\",\"sha1\":\"cd\"}}],"
                + "\"dependencies\":[{\"project_id\":\"AANobbMI\",\"version_id\":null,\"dependency_type\":\"required\"}]}";
    }

    @Test
    void prefersReleaseOverNewerBeta() {
        JsonArray list = JsonParser.parseString("[" + version("b2", "beta") + "," + version("r1", "release") + "]").getAsJsonArray();
        ModrinthClient.ModVersion v = ModrinthClient.pick(list);
        assertEquals("r1", v.versionId());
        assertEquals("r1.jar", v.fileName(), "the primary file is used");
        assertEquals("AB", v.sha512());
        assertEquals(1, v.dependencies().size());
        assertEquals("required", v.dependencies().get(0).type());
    }

    @Test
    void fallsBackToBetaThenAlpha() {
        JsonArray betas = JsonParser.parseString("[" + version("a3", "alpha") + "," + version("b2", "beta") + "]").getAsJsonArray();
        assertEquals("b2", ModrinthClient.pick(betas).versionId());
        JsonArray alphas = JsonParser.parseString("[" + version("a3", "alpha") + "]").getAsJsonArray();
        assertEquals("a3", ModrinthClient.pick(alphas).versionId());
        assertNull(ModrinthClient.pick(new JsonArray()));
    }
}

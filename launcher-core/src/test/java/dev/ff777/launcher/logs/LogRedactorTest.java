package dev.ff777.launcher.logs;

import com.sun.net.httpserver.HttpServer;
import dev.ff777.launcher.util.Http;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LogRedactorTest {
    private final LogRedactor redactor = new LogRedactor(List.of("Ff777Player", "Alt_Name"), "/home/jamie");

    @Test
    void hidesSecretsAndPersonalDetails() {
        String log = String.join("\n",
                "[main] Launching with --username Ff777Player --uuid 069a79f444e94726a5befca90e38aaf5 --accessToken eyJhbGciOiJIUzI1NiJ9.eyJ4dWlkIjoiMSJ9.abc123 --xuid 2535400000000000",
                "[Render thread/INFO]: Setting user: Ff777Player",
                "(Session ID is token:0123456789abcdef0123:069a79f4-44e9-4726-a5be-fca90e38aaf5)",
                "Authorization: Bearer abcdefghijklmnop.qrstuv",
                "refresh_token=M.C123_BAY.secretvalue",
                "Loading /home/jamie/.local/share/ff777-launcher/instances/a/minecraft/options.txt",
                "C:\\Users\\Jamie\\AppData\\Roaming\\FF777Launcher",
                "Contact me at someone@example.com",
                "Connecting to 203.0.113.9, 25565 and 127.0.0.1",
                "player alt_name joined; version 999.1.1.1",
                "Null id 00000000-0000-0000-0000-000000000000 stays");
        String out = redactor.redact(log);
        for (String leak : new String[]{"Ff777Player", "069a79f4", "eyJhbGci", "2535400000000000", "0123456789abcdef",
                "abcdefghijklmnop", "secretvalue", "jamie", "Jamie", "someone@example.com", "203.0.113.9", "alt_name"}) {
            assertFalse(out.contains(leak), "leaked " + leak + " in:\n" + out);
        }
        assertTrue(out.contains("--username <name>"), out);
        assertTrue(out.contains("--uuid <uuid>"), out);
        assertTrue(out.contains("--accessToken <token>"), out);
        assertTrue(out.contains("<home>/.local/share/ff777-launcher"), out);
        assertTrue(out.contains("C:\\Users\\<name>\\AppData"), out);
        assertTrue(out.contains("127.0.0.1"), "loopback stays: " + out);
        assertTrue(out.contains("999.1.1.1"), "numbers that cannot be addresses stay: " + out);
        assertTrue(out.contains("00000000-0000-0000-0000-000000000000"), out);
        assertEquals(out, redactor.redact(out), "redacting twice changes nothing");
    }

    @Test
    void shortNamesAreNotUsedAsPatterns() {
        LogRedactor r = new LogRedactor(List.of("ab", " "), null);
        assertEquals("about abc", r.redact("about abc"));
    }

    @Test
    void uploadSendsTheRedactedLogAndChecksTheAnswer() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        List<String> bodies = new ArrayList<>();
        String[] answer = {"{\"success\":true,\"id\":\"AbC12de\",\"url\":\"https://mclo.gs/AbC12de\"}"};
        server.createContext("/1/log", ex -> {
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            assertEquals("POST", ex.getRequestMethod());
            bodies.add(URLDecoder.decode(body.substring("content=".length()), StandardCharsets.UTF_8));
            byte[] b = answer[0].getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, b.length);
            ex.getResponseBody().write(b);
            ex.close();
        });
        server.start();
        try {
            LogUpload upload = new LogUpload(new Http("FF777-Test"), "http://127.0.0.1:" + server.getAddress().getPort());
            assertEquals("https://mclo.gs/AbC12de", upload.upload("hello Ff777Player\n--accessToken secret123", redactor));
            assertEquals("hello <name>\n--accessToken <token>", bodies.get(0));

            answer[0] = "{\"success\":true,\"url\":\"https://evil.example/AbC12de\"}";
            assertThrows(LogUpload.UploadException.class, () -> upload.upload("x", redactor));
            answer[0] = "{\"success\":false,\"error\":\"Content too long\"}";
            LogUpload.UploadException e = assertThrows(LogUpload.UploadException.class, () -> upload.upload("x", redactor));
            assertTrue(e.getMessage().contains("Content too long"));
            assertThrows(LogUpload.UploadException.class, () -> upload.upload("   ", redactor));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void onlyMclogsPagesAreAccepted() {
        assertTrue(LogUpload.isServicePage("https://mclo.gs/AbC12de"));
        assertFalse(LogUpload.isServicePage("http://mclo.gs/AbC12de"));
        assertFalse(LogUpload.isServicePage("https://mclo.gs.evil.example/AbC12de"));
        assertFalse(LogUpload.isServicePage("https://user@mclo.gs/AbC12de"));
        assertFalse(LogUpload.isServicePage("https://mclo.gs:8443/AbC12de"));
        assertFalse(LogUpload.isServicePage("https://mclo.gs/a/b"));
        assertFalse(LogUpload.isServicePage("https://mclo.gs/AbC12de?x=1"));
        assertFalse(LogUpload.isServicePage(null));
    }

    @Test
    void longLogsKeepTheirEnd() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < LogUpload.MAX_LINES + 10; i++) b.append("line ").append(i).append('\n');
        String limited = LogUpload.limit(b.toString());
        assertFalse(limited.startsWith("line 0\n"));
        assertTrue(limited.contains("line " + (LogUpload.MAX_LINES + 9)));
        assertTrue(limited.split("\n", -1).length <= LogUpload.MAX_LINES);
    }
}

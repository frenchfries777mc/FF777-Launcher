package dev.ff777.launcher.net;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Server List Ping against a tiny local server that speaks the status protocol. */
class ServerPingTest {
    private ServerSocket server;
    private final List<String> handshakeHosts = new ArrayList<>();
    private final List<Integer> protocols = new ArrayList<>();

    @AfterEach
    void stop() throws IOException {
        if (server != null) server.close();
    }

    /** Answers one status request with {@code json}, or with a pre-1.7 kick packet when {@code legacy}. */
    private int serve(String json, boolean legacy, boolean answerPing) throws IOException {
        server = new ServerSocket(0, 5, InetAddress.getLoopbackAddress());
        Thread t = new Thread(() -> {
            try (Socket s = server.accept()) {
                DataInputStream in = new DataInputStream(s.getInputStream());
                DataOutputStream out = new DataOutputStream(s.getOutputStream());
                if (legacy) {
                    in.read();
                    String text = "§1\0" + "73\0" + "1.6.4\0" + "§aOld §lserver\0" + "3\0" + "20";
                    out.write(0xFF);
                    out.writeShort(text.length());
                    out.write(text.getBytes(StandardCharsets.UTF_16BE));
                    out.flush();
                    return;
                }
                int len = ServerPing.readVarInt(in, in.read());
                DataInputStream h = new DataInputStream(new java.io.ByteArrayInputStream(in.readNBytes(len)));
                assertEquals(0, ServerPing.readVarInt(h, h.read()));
                protocols.add(ServerPing.readVarInt(h, h.read()));
                int hostLen = ServerPing.readVarInt(h, h.read());
                handshakeHosts.add(new String(h.readNBytes(hostLen), StandardCharsets.UTF_8) + ":" + h.readUnsignedShort());
                assertEquals(1, ServerPing.readVarInt(h, h.read()));
                int reqLen = ServerPing.readVarInt(in, in.read());
                in.readNBytes(reqLen);
                ByteArrayOutputStream body = new ByteArrayOutputStream();
                ServerPing.writeVarInt(body, 0);
                byte[] js = json.getBytes(StandardCharsets.UTF_8);
                ServerPing.writeVarInt(body, js.length);
                body.write(js);
                ServerPing.writeVarInt(out, body.size());
                out.write(body.toByteArray());
                out.flush();
                if (!answerPing) return;
                int pingLen = ServerPing.readVarInt(in, in.read());
                byte[] ping = in.readNBytes(pingLen);
                ServerPing.writeVarInt(out, ping.length);
                out.write(ping);
                out.flush();
            } catch (IOException ignored) {
                // The test checks what the client saw.
            }
        });
        t.setDaemon(true);
        t.start();
        return server.getLocalPort();
    }

    private static final String STATUS = """
            {"version":{"name":"Paper 1.21.4","protocol":769},
             "players":{"max":50,"online":7,"sample":[{"name":"§aAlex","id":"00000000-0000-0000-0000-000000000000"}]},
             "description":{"text":"§6Welcome","extra":[{"text":" to "},{"text":"FF777\\n","bold":true},"second line"]}}""";

    @Test
    void readsPlayersVersionMotdAndPing() throws IOException {
        int port = serve(STATUS, false, true);
        ServerPing.Status s = new ServerPing(h -> fail("no SRV lookup with a port"), 3000).ping("127.0.0.1:" + port);
        assertEquals(7, s.online());
        assertEquals(50, s.max());
        assertEquals("Paper 1.21.4", s.version());
        assertEquals(769, s.protocol());
        assertEquals("Welcome to FF777\nsecond line", s.motd());
        assertEquals(List.of("Alex"), s.samplePlayers());
        assertTrue(s.pingMillis() >= 0, "ping measured");
        assertEquals(List.of(47), protocols);
        assertEquals(List.of("127.0.0.1:" + port), handshakeHosts);
    }

    @Test
    void statusWithoutPongStillCounts() throws IOException {
        int port = serve("{\"description\":\"Plain §ctext\",\"players\":{\"max\":1,\"online\":0}}", false, false);
        ServerPing.Status s = new ServerPing(h -> null, 3000).ping("127.0.0.1:" + port);
        assertEquals("Plain text", s.motd());
        assertEquals(-1, s.pingMillis());
        assertEquals("", s.version());
    }

    @Test
    void srvRecordRedirectsButHandshakeKeepsTheTypedName() throws IOException {
        int port = serve(STATUS, false, true);
        List<String> asked = new ArrayList<>();
        ServerPing ping = new ServerPing(host -> {
            asked.add(host);
            return "127.0.0.1.:" + port;
        }, 3000);
        assertEquals(7, ping.ping("play.example.test").online());
        assertEquals(List.of("play.example.test"), asked);
        assertEquals(List.of("play.example.test:25565"), handshakeHosts);
    }

    @Test
    void legacyServersAnswerWithAKickPacket() throws IOException {
        int port = serve(null, true, false);
        ServerPing.Status s = new ServerPing(h -> null, 3000).ping("127.0.0.1:" + port);
        assertEquals(3, s.online());
        assertEquals(20, s.max());
        assertEquals("1.6.4", s.version());
        assertEquals(73, s.protocol());
        assertEquals("Old server", s.motd());
    }

    @Test
    void parsingHelpers() throws IOException {
        assertEquals(new ServerPing.Target("mc.example.com", 25565, false, false), ServerPing.parse("mc.example.com"));
        assertEquals(new ServerPing.Target("mc.example.com", 25570, true, false), ServerPing.parse("mc.example.com:25570"));
        assertEquals(new ServerPing.Target("10.0.0.2", 25565, false, true), ServerPing.parse("10.0.0.2"));
        assertEquals(new ServerPing.Target("::1", 25566, true, true), ServerPing.parse("[::1]:25566"));
        assertEquals("abc", ServerPing.plainText(dev.ff777.launcher.version.Json.parse("[\"a\",{\"text\":\"b\"},{\"translate\":\"c\"}]")));
        assertEquals("one\ntwo", ServerPing.cleanMotd("\n  one  \n two\nthree"));
        assertEquals(new ServerPing.Status(2, 10, "", -1, "Beta", -1, List.of()), ServerPing.parseLegacy("Beta§2§10", -1));
        assertThrows(IOException.class, () -> new ServerPing(h -> null, 500).ping("not an address"));
        assertThrows(IOException.class, () -> ServerPing.parseStatus("[]", 0));
    }
}

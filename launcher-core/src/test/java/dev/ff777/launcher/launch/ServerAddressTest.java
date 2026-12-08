package dev.ff777.launcher.launch;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ServerAddressTest {
    @Test
    void acceptsUsualAddresses() {
        assertEquals("play.example.net", ServerAddress.normalize("  Play.Example.net "));
        assertEquals("mc.example.org:25566", ServerAddress.normalize("mc.example.org:25566"));
        assertEquals("127.0.0.1", ServerAddress.normalize("127.0.0.1"));
        assertEquals("[::1]:25565", ServerAddress.normalize("[::1]:25565"));
    }

    @Test
    void rejectsBadAddresses() {
        assertNull(ServerAddress.normalize(""));
        assertNull(ServerAddress.normalize("http://example.com"));
        assertNull(ServerAddress.normalize("example.com:0"));
        assertNull(ServerAddress.normalize("example.com:70000"));
        assertNull(ServerAddress.normalize("a b.com"));
        assertNull(ServerAddress.normalize("-x.com"));
        assertNull(ServerAddress.normalize("x..com"));
        assertNull(ServerAddress.normalize("--server evil"));
        assertNull(ServerAddress.normalize("a:1:2"));
    }
}

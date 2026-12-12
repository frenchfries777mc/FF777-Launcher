package dev.ff777.launcher.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.ff777.launcher.launch.ServerAddress;
import dev.ff777.launcher.version.Json;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import java.util.Locale;

/**
 * Asks a server for its status the way the game's multiplayer screen does (Server List Ping): players online, the
 * server's version, its message of the day and the round-trip time. Only the status is read; nothing logs in, so no
 * account or token is involved. Servers from before 1.7 answer with the old "kick" format, which is read too.
 */
public final class ServerPing {
    /** Protocol number sent in the handshake. Servers answer status requests for any protocol; 47 is 1.8. */
    static final int PROTOCOL = 47;
    static final int DEFAULT_PORT = 25565;
    /** A status answer is a JSON string of at most 32767 characters (up to 3 bytes each) plus a favicon. */
    private static final int MAX_PACKET = 1 << 20;

    /** What a server reports. {@code motd} is plain text (formatting codes removed, lines kept). */
    public record Status(int online, int max, String version, int protocol, String motd, long pingMillis,
                         List<String> samplePlayers) {
    }

    /** Looks up {@code _minecraft._tcp} SRV records, so "play.example.com" can point at another host and port. */
    public interface SrvResolver {
        /** The target as {@code host:port}, or null when the name has no SRV record. */
        String resolve(String host);
    }

    private final SrvResolver srv;
    private final int timeoutMillis;

    public ServerPing() {
        this(ServerPing::lookupSrv, 4000);
    }

    public ServerPing(SrvResolver srv, int timeoutMillis) {
        this.srv = srv;
        this.timeoutMillis = timeoutMillis;
    }

    /** Pings an address as the player typed it ({@code host}, {@code host:port} or {@code [ipv6]:port}). */
    public Status ping(String address) throws IOException {
        String normalized = ServerAddress.normalize(address);
        if (normalized == null) throw new IOException("Not a server address: " + address);
        Target target = parse(normalized);
        if (!target.portGiven && !target.literal) {
            String resolved = null;
            try {
                resolved = srv.resolve(target.host);
            } catch (RuntimeException ignored) {
                // No DNS service or a broken answer: fall back to the name itself, like the game does.
            }
            Target viaSrv = resolved == null ? null : parseSrvTarget(resolved);
            // The handshake still names the host the player typed; some proxies route by it.
            if (viaSrv != null) return ping(viaSrv.host, viaSrv.port, target.host, target.port);
        }
        return ping(target.host, target.port, target.host, target.port);
    }

    private Status ping(String connectHost, int connectPort, String handshakeHost, int handshakePort) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(connectHost, connectPort), timeoutMillis);
            socket.setSoTimeout(timeoutMillis);
            socket.setTcpNoDelay(true);
            DataOutputStream out = new DataOutputStream(socket.getOutputStream());
            DataInputStream in = new DataInputStream(socket.getInputStream());

            ByteArrayOutputStream handshake = new ByteArrayOutputStream();
            DataOutputStream h = new DataOutputStream(handshake);
            writeVarInt(h, 0x00);
            writeVarInt(h, PROTOCOL);
            writeString(h, handshakeHost);
            h.writeShort(handshakePort);
            writeVarInt(h, 1); // next state: status
            writePacket(out, handshake.toByteArray());
            writePacket(out, new byte[]{0x00}); // status request
            out.flush();

            int first = in.read();
            if (first < 0) throw new EOFException("The server closed the connection");
            if (first == 0xFF) return legacy(in, -1);

            int length = readVarInt(in, first);
            if (length <= 0 || length > MAX_PACKET) throw new IOException("Bad status packet length " + length);
            byte[] packet = in.readNBytes(length);
            if (packet.length != length) throw new EOFException("Short status packet");
            DataInputStream p = new DataInputStream(new java.io.ByteArrayInputStream(packet));
            if (readVarInt(p, p.read()) != 0x00) throw new IOException("Unexpected packet instead of the status");
            String json = readString(p, MAX_PACKET);

            long pingMillis;
            try {
                long sent = System.nanoTime();
                ByteArrayOutputStream ping = new ByteArrayOutputStream();
                DataOutputStream pp = new DataOutputStream(ping);
                writeVarInt(pp, 0x01);
                pp.writeLong(sent);
                writePacket(out, ping.toByteArray());
                out.flush();
                int pongLength = readVarInt(in, in.read());
                byte[] pong = in.readNBytes(Math.min(pongLength, 64));
                pingMillis = pong.length >= 9 && pong[0] == 0x01 ? Math.max(0, (System.nanoTime() - sent) / 1_000_000) : -1;
            } catch (IOException e) {
                pingMillis = -1; // Some servers close after the status; the status itself is still good.
            }
            return parseStatus(json, pingMillis);
        }
    }

    /** Reads the JSON status answer. Unknown or missing fields become 0 / empty rather than errors. */
    static Status parseStatus(String json, long pingMillis) throws IOException {
        JsonElement root = Json.parse(json);
        if (!root.isJsonObject()) throw new IOException("The status is not a JSON object");
        JsonObject o = root.getAsJsonObject();
        JsonObject players = Json.object(o, "players");
        JsonObject version = Json.object(o, "version");
        List<String> sample = new ArrayList<>();
        JsonArray list = players == null ? null : Json.array(players, "sample");
        if (list != null) {
            for (JsonElement e : list) {
                if (sample.size() >= 12) break;
                if (e.isJsonObject()) {
                    String name = Json.string(e.getAsJsonObject(), "name");
                    if (name != null && !name.isBlank()) sample.add(stripCodes(name));
                }
            }
        }
        return new Status(
                players == null ? 0 : (int) Json.number(players, "online", 0),
                players == null ? 0 : (int) Json.number(players, "max", 0),
                version == null ? "" : stripCodes(nullToEmpty(Json.string(version, "name"))),
                version == null ? -1 : (int) Json.number(version, "protocol", -1),
                cleanMotd(plainText(o.get("description"))),
                pingMillis,
                List.copyOf(sample));
    }

    /** Flattens a chat component (a string, an object with text/extra/translate, or an array) to plain text. */
    static String plainText(JsonElement component) {
        StringBuilder out = new StringBuilder();
        appendText(component, out, 0);
        return out.toString();
    }

    private static void appendText(JsonElement e, StringBuilder out, int depth) {
        if (e == null || e.isJsonNull() || depth > 32 || out.length() > 4096) return;
        if (e.isJsonPrimitive()) {
            out.append(e.getAsString());
        } else if (e.isJsonArray()) {
            for (JsonElement child : e.getAsJsonArray()) appendText(child, out, depth + 1);
        } else if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            JsonElement text = o.get("text");
            if (text != null && text.isJsonPrimitive()) out.append(text.getAsString());
            else if (o.has("translate") && o.get("translate").isJsonPrimitive()) out.append(o.get("translate").getAsString());
            JsonElement extra = o.get("extra");
            if (extra != null) appendText(extra, out, depth + 1);
        }
    }

    /** Removes {@code §x} formatting codes and trims each line; at most two lines, like the game shows. */
    static String cleanMotd(String motd) {
        String[] lines = stripCodes(motd).split("\\R");
        StringBuilder out = new StringBuilder();
        int count = 0;
        for (String line : lines) {
            String t = line.strip();
            if (t.isEmpty() && out.isEmpty()) continue;
            if (count == 2) break;
            if (!out.isEmpty()) out.append('\n');
            out.append(t);
            count++;
        }
        String s = out.toString().strip();
        return s.length() > 200 ? s.substring(0, 200) : s;
    }

    static String stripCodes(String s) {
        return s.replaceAll("§.?", "").replaceAll("[\\p{Cntrl}&&[^\\n]]", "");
    }

    /** The pre-1.7 answer: a kick packet whose UTF-16 text is {@code §1\0protocol\0version\0motd\0online\0max}. */
    private static Status legacy(DataInputStream in, long pingMillis) throws IOException {
        int chars = in.readUnsignedShort();
        if (chars > 32767) throw new IOException("Bad legacy status");
        byte[] raw = in.readNBytes(chars * 2);
        String text = new String(raw, StandardCharsets.UTF_16BE);
        return parseLegacy(text, pingMillis);
    }

    static Status parseLegacy(String text, long pingMillis) throws IOException {
        if (text.startsWith("§1\0")) {
            String[] f = text.split("\0", -1);
            if (f.length >= 6) {
                return new Status(parseInt(f[4]), parseInt(f[5]), stripCodes(f[2]), parseInt(f[1]), cleanMotd(f[3]),
                        pingMillis, List.of());
            }
        }
        // Beta-era servers: motd§online§max
        String[] f = text.split("§", -1);
        if (f.length >= 3) {
            return new Status(parseInt(f[f.length - 2]), parseInt(f[f.length - 1]), "", -1,
                    cleanMotd(String.join("§", java.util.Arrays.copyOf(f, f.length - 2))), pingMillis, List.of());
        }
        throw new IOException("Unrecognised legacy status");
    }

    private static int parseInt(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ---- addresses ---------------------------------------------------------------------------------------------

    record Target(String host, int port, boolean portGiven, boolean literal) {
    }

    /** Splits a normalized address. IP literals never get an SRV lookup. */
    static Target parse(String normalized) {
        String host = normalized;
        String port = null;
        boolean literal;
        if (normalized.startsWith("[")) {
            int close = normalized.indexOf(']');
            host = normalized.substring(1, close);
            if (close + 1 < normalized.length()) port = normalized.substring(close + 2);
            literal = true;
        } else {
            int colon = normalized.indexOf(':');
            if (colon >= 0) {
                host = normalized.substring(0, colon);
                port = normalized.substring(colon + 1);
            }
            literal = host.matches("\\d{1,3}(\\.\\d{1,3}){3}");
        }
        return new Target(host, port == null ? DEFAULT_PORT : Integer.parseInt(port), port != null, literal);
    }

    private static Target parseSrvTarget(String hostPort) {
        int colon = hostPort.lastIndexOf(':');
        if (colon <= 0) return null;
        String host = hostPort.substring(0, colon);
        if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        try {
            int port = Integer.parseInt(hostPort.substring(colon + 1));
            if (port < 1 || port > 65535 || host.isEmpty() || !host.matches("[A-Za-z0-9.\\-]+")) return null;
            return new Target(host.toLowerCase(Locale.ROOT), port, true, false);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * SRV lookup through Java's own DNS client (module {@code jdk.naming.dns}; the installers include it). Returns the
     * record with the lowest priority value, or null when there is none or DNS is unavailable.
     */
    static String lookupSrv(String host) {
        Hashtable<String, String> env = new Hashtable<>();
        env.put("java.naming.factory.initial", "com.sun.jndi.dns.DnsContextFactory");
        env.put("com.sun.jndi.dns.timeout.initial", "1500");
        env.put("com.sun.jndi.dns.timeout.retries", "1");
        try {
            javax.naming.directory.DirContext ctx = new javax.naming.directory.InitialDirContext(env);
            try {
                javax.naming.directory.Attribute attr = ctx.getAttributes("_minecraft._tcp." + host, new String[]{"SRV"}).get("SRV");
                if (attr == null) return null;
                String best = null;
                int bestPriority = Integer.MAX_VALUE;
                for (int i = 0; i < attr.size(); i++) {
                    // "priority weight port target"
                    String[] f = String.valueOf(attr.get(i)).trim().split("\\s+");
                    if (f.length != 4) continue;
                    int priority = Integer.parseInt(f[0]);
                    if (priority < bestPriority) {
                        bestPriority = priority;
                        best = f[3] + ":" + f[2];
                    }
                }
                return best;
            } finally {
                ctx.close();
            }
        } catch (javax.naming.NamingException | NumberFormatException | NoClassDefFoundError e) {
            return null;
        }
    }

    // ---- wire format -------------------------------------------------------------------------------------------

    static void writeVarInt(OutputStream out, int value) throws IOException {
        while ((value & ~0x7F) != 0) {
            out.write((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        out.write(value);
    }

    /** Reads a VarInt whose first byte was already read (pass -1 at end of stream). */
    static int readVarInt(InputStream in, int first) throws IOException {
        int value = 0;
        int shift = 0;
        int b = first;
        while (true) {
            if (b < 0) throw new EOFException("End of stream inside a number");
            value |= (b & 0x7F) << shift;
            if ((b & 0x80) == 0) return value;
            shift += 7;
            if (shift >= 35) throw new IOException("Number too long");
            b = in.read();
        }
    }

    private static void writeString(DataOutputStream out, String s) throws IOException {
        byte[] bytes = s.getBytes(StandardCharsets.UTF_8);
        writeVarInt(out, bytes.length);
        out.write(bytes);
    }

    private static String readString(DataInputStream in, int max) throws IOException {
        int length = readVarInt(in, in.read());
        if (length < 0 || length > max) throw new IOException("Bad string length " + length);
        byte[] bytes = in.readNBytes(length);
        if (bytes.length != length) throw new EOFException("Short string");
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static void writePacket(DataOutputStream out, byte[] body) throws IOException {
        writeVarInt(out, body.length);
        out.write(body);
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}

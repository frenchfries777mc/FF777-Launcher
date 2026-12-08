package dev.ff777.launcher.launch;

import java.util.Locale;

/** Checks server addresses typed by the player: {@code host}, {@code host:port} or {@code [ipv6]:port}. */
public final class ServerAddress {
    private ServerAddress() {
    }

    /** The address trimmed and lower-cased, or null when it is not a usable server address. */
    public static String normalize(String address) {
        if (address == null) return null;
        String a = address.trim().toLowerCase(Locale.ROOT);
        if (a.isEmpty() || a.length() > 260 || !a.matches("[a-z0-9.\\-\\[\\]:]+")) return null;
        String host = a;
        String port = null;
        if (a.startsWith("[")) {
            int close = a.indexOf(']');
            if (close < 2) return null;
            host = a.substring(1, close);
            String rest = a.substring(close + 1);
            if (!rest.isEmpty()) {
                if (!rest.startsWith(":")) return null;
                port = rest.substring(1);
            }
            if (!host.matches("[0-9a-f:.]+")) return null;
        } else {
            int colon = a.indexOf(':');
            if (colon >= 0) {
                if (a.indexOf(':', colon + 1) >= 0) return null;
                host = a.substring(0, colon);
                port = a.substring(colon + 1);
            }
            if (host.isEmpty() || host.length() > 253 || host.startsWith(".") || host.startsWith("-")
                    || host.endsWith("-") || host.contains("..")) return null;
        }
        if (port != null) {
            if (!port.matches("\\d{1,5}")) return null;
            int p = Integer.parseInt(port);
            if (p < 1 || p > 65535) return null;
        }
        return a;
    }
}

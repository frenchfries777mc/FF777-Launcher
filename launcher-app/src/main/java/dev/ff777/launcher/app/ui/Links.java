package dev.ff777.launcher.app.ui;

import dev.ff777.launcher.update.Updater;

import java.awt.Desktop;
import java.net.URI;
import java.util.Locale;
import java.util.Set;

/**
 * Opens web pages in the system browser. Only a fixed list of sites can be opened (Modrinth, the graphics driver
 * pages, GitHub for the launcher's own releases and a log page on mclo.gs that the player shared), never an address taken from a project description, a log or anywhere else.
 */
public final class Links {
    private static final Set<String> HOSTS = Set.of("modrinth.com", "www.nvidia.com", "www.amd.com", "www.intel.com", "github.com");

    private Links() {
    }

    public static boolean allowed(String url) {
        if (url == null) return false;
        try {
            URI uri = URI.create(url);
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            // A shared log's page on mclo.gs, exactly as the upload answered it (https://mclo.gs/<id>).
            if (dev.ff777.launcher.logs.LogUpload.isServicePage(url)) return true;
            if (!"https".equals(uri.getScheme()) || !HOSTS.contains(host) || uri.getUserInfo() != null || uri.getPort() != -1) return false;
            // On GitHub only this launcher's own project pages.
            return !host.equals("github.com") || (uri.getPath() != null && uri.getPath().startsWith("/" + Updater.REPOSITORY + "/"));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** Opens the page off the event thread (some desktops block while the browser starts). */
    public static void open(String url) {
        if (!allowed(url)) return;
        Thread t = new Thread(() -> {
            try {
                URI uri = URI.create(url);
                if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                    Desktop.getDesktop().browse(uri);
                } else if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("linux")) {
                    new ProcessBuilder("xdg-open", uri.toString()).start();
                }
            } catch (Exception ignored) {
                // No browser available.
            }
        }, "ff777-open-link");
        t.setDaemon(true);
        t.start();
    }
}

package dev.ff777.launcher.app.ui;

import dev.ff777.launcher.util.Hashing;
import dev.ff777.launcher.util.Http;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Project icons and screenshots from Modrinth's CDN, downloaded once into the launcher's cache folder and kept in
 * memory while shown. Images from any other host are not loaded. All methods run on the Swing thread.
 */
public final class RemoteImages {
    private static final long MAX_BYTES = 12L << 20;
    private static final int MEMORY_ENTRIES = 160;

    private final Http http;
    private final Path dir;
    private final ExecutorService pool = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "ff777-images");
        t.setDaemon(true);
        return t;
    });
    private final Map<String, BufferedImage> memory = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, BufferedImage> eldest) {
            return size() > MEMORY_ENTRIES;
        }
    };
    private final Map<String, List<Runnable>> waiting = new HashMap<>();
    private final Map<String, Boolean> failed = new HashMap<>();

    public RemoteImages(Http http, Path dir) {
        this.http = http;
        this.dir = dir;
        ImageIO.scanForPlugins();
    }

    public static boolean allowed(String url) {
        if (url == null) return false;
        try {
            URI uri = URI.create(url);
            return "https".equals(uri.getScheme()) && "cdn.modrinth.com".equals(uri.getHost().toLowerCase(Locale.ROOT));
        } catch (RuntimeException e) {
            return false;
        }
    }

    /**
     * The image scaled to fit {@code w}x{@code h} (or to cover it when {@code cover}), or null while it loads;
     * {@code ready} runs once it has loaded.
     */
    public BufferedImage get(String url, int w, int h, boolean cover, Runnable ready) {
        if (!allowed(url) || failed.containsKey(url)) return null;
        String key = url + "#" + w + "x" + h + (cover ? "c" : "");
        BufferedImage image = memory.get(key);
        if (image != null) return image;
        List<Runnable> list = waiting.get(key);
        if (list != null) {
            if (ready != null) list.add(ready);
            return null;
        }
        list = new ArrayList<>();
        if (ready != null) list.add(ready);
        waiting.put(key, list);
        pool.submit(() -> {
            BufferedImage result = null;
            try {
                result = scale(load(url), w, h, cover);
            } catch (IOException | RuntimeException e) {
                // Shown as a placeholder.
            }
            BufferedImage done = result;
            SwingUtilities.invokeLater(() -> {
                List<Runnable> callbacks = waiting.remove(key);
                if (done != null) memory.put(key, done);
                else failed.put(url, true);
                if (callbacks != null) callbacks.forEach(Runnable::run);
            });
        });
        return null;
    }

    private BufferedImage load(String url) throws IOException {
        String name = Hashing.sha1Hex(url.getBytes(StandardCharsets.UTF_8));
        Path file = dir.resolve(name.substring(0, 2)).resolve(name);
        if (!Files.isRegularFile(file)) http.download(url, file, null, -1);
        if (Files.size(file) > MAX_BYTES) throw new IOException("Image too large");
        BufferedImage image = ImageIO.read(file.toFile());
        if (image == null) throw new IOException("Unreadable image");
        return image;
    }

    /** High-quality downscale: halves in steps, then a final bilinear pass. */
    static BufferedImage scale(BufferedImage src, int w, int h, boolean cover) {
        double ratio = cover ? Math.max((double) w / src.getWidth(), (double) h / src.getHeight())
                : Math.min((double) w / src.getWidth(), (double) h / src.getHeight());
        int tw = Math.max(1, (int) Math.round(src.getWidth() * ratio));
        int th = Math.max(1, (int) Math.round(src.getHeight() * ratio));
        BufferedImage current = src;
        boolean pixelArt = src.getWidth() <= 64 && src.getHeight() <= 64;
        while (!pixelArt && current.getWidth() / 2 >= tw && current.getHeight() / 2 >= th) {
            current = draw(current, current.getWidth() / 2, current.getHeight() / 2, false);
        }
        BufferedImage scaled = draw(current, tw, th, pixelArt);
        if (!cover) return scaled;
        int x = Math.max(0, (tw - w) / 2);
        int y = Math.max(0, (th - h) / 2);
        return scaled.getSubimage(x, y, Math.min(w, tw), Math.min(h, th));
    }

    private static BufferedImage draw(BufferedImage src, int w, int h, boolean nearest) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, nearest
                ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR : RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return out;
    }
}

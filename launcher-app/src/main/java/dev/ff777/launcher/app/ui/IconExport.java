package dev.ff777.launcher.app.ui;

import javax.imageio.ImageIO;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Writes the launcher icon as {@code ff777.png} (256 px) and {@code ff777.ico} (16 to 256 px) for the installers, so
 * the packaged app uses the same mark as the window. Run by the {@code packageIcons} Gradle task:
 * {@code IconExport <output folder>}.
 */
public final class IconExport {
    private IconExport() {
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 1) throw new IllegalArgumentException("usage: IconExport <output folder>");
        System.setProperty("java.awt.headless", "true");
        Path out = Path.of(args[0]);
        Files.createDirectories(out);
        Theme.loadFonts();
        List<byte[]> pngs = new ArrayList<>();
        List<Integer> sizes = new ArrayList<>();
        for (Image image : Logo.windowIcons()) {
            BufferedImage img = (BufferedImage) image;
            pngs.add(png(img));
            sizes.add(img.getWidth());
        }
        Files.write(out.resolve("ff777.png"), pngs.get(pngs.size() - 1));
        Files.write(out.resolve("ff777.ico"), ico(pngs, sizes));
    }

    private static byte[] png(BufferedImage img) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(img, "png", bytes);
        return bytes.toByteArray();
    }

    /** An ICO file whose entries are PNG images (supported since Windows Vista). */
    static byte[] ico(List<byte[]> pngs, List<Integer> sizes) {
        int count = pngs.size();
        int total = 6 + 16 * count + pngs.stream().mapToInt(p -> p.length).sum();
        ByteBuffer buf = ByteBuffer.allocate(total).order(ByteOrder.LITTLE_ENDIAN);
        buf.putShort((short) 0).putShort((short) 1).putShort((short) count);
        int offset = 6 + 16 * count;
        for (int i = 0; i < count; i++) {
            int size = sizes.get(i);
            buf.put((byte) (size >= 256 ? 0 : size)).put((byte) (size >= 256 ? 0 : size));
            buf.put((byte) 0).put((byte) 0);
            buf.putShort((short) 1).putShort((short) 32);
            buf.putInt(pngs.get(i).length).putInt(offset);
            offset += pngs.get(i).length;
        }
        for (byte[] png : pngs) buf.put(png);
        return buf.array();
    }
}

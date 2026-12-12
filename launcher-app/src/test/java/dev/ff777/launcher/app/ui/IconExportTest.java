package dev.ff777.launcher.app.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class IconExportTest {
    @Test
    void writesPngAndIcoWithEverySize(@TempDir Path dir) throws Exception {
        IconExport.main(new String[]{dir.toString()});

        BufferedImage png = ImageIO.read(dir.resolve("ff777.png").toFile());
        assertNotNull(png);
        assertEquals(256, png.getWidth());

        byte[] ico = Files.readAllBytes(dir.resolve("ff777.ico"));
        ByteBuffer buf = ByteBuffer.wrap(ico).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(0, buf.getShort(0));
        assertEquals(1, buf.getShort(2));
        int count = buf.getShort(4);
        assertEquals(6, count);
        int[] expected = {16, 32, 48, 64, 128, 0};
        for (int i = 0; i < count; i++) {
            int entry = 6 + 16 * i;
            assertEquals(expected[i], ico[entry] & 0xFF);
            int size = buf.getInt(entry + 8);
            int offset = buf.getInt(entry + 12);
            // Each entry points at a whole PNG inside the file.
            assertEquals((byte) 0x89, ico[offset]);
            assertEquals('P', ico[offset + 1]);
            assertEquals(true, offset + size <= ico.length);
        }
    }
}

package dev.ff777.launcher.app;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** Cuts the 8x8 face out of a Minecraft skin and lays the hat layer over it. */
final class SkinFace {
    private SkinFace() {
    }

    static BufferedImage from(BufferedImage skin) {
        if (skin == null || skin.getWidth() != 64 || (skin.getHeight() != 64 && skin.getHeight() != 32)) return null;
        BufferedImage face = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = face.createGraphics();
        g.drawImage(skin.getSubimage(8, 8, 8, 8), 0, 0, null);
        g.drawImage(skin.getSubimage(40, 8, 8, 8), 0, 0, null);
        g.dispose();
        return face;
    }
}

package dev.ff777.launcher.app.ui;

import javax.swing.JComponent;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/**
 * The front of a Minecraft skin, drawn flat like the game's skin preview: head, body, arms and legs with their outer
 * layers. Old 64×32 skins have no separate left arm and leg, so the right ones are mirrored, as the game does.
 */
public final class SkinPreview extends JComponent {
    private BufferedImage skin;
    private boolean slim;

    public SkinPreview(int scale) {
        Dimension size = new Dimension(16 * scale + 16, 32 * scale + 16);
        setPreferredSize(size);
        setMinimumSize(size);
        setOpaque(false);
    }

    /** Shows this skin (null shows an empty frame). */
    public void show(BufferedImage skin, boolean slim) {
        this.skin = skin != null && skin.getWidth() == 64 && (skin.getHeight() == 64 || skin.getHeight() == 32) ? skin : null;
        this.slim = slim;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Theme.antialias(g);
        g.setColor(Theme.WHITE_1);
        g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
        if (skin == null) {
            g.dispose();
            return;
        }
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        int scale = Math.max(1, Math.min((getWidth() - 16) / 16, (getHeight() - 16) / 32));
        int ox = (getWidth() - 16 * scale) / 2;
        int oy = (getHeight() - 32 * scale) / 2;
        boolean modern = skin.getHeight() == 64;
        int arm = slim ? 3 : 4;
        // Head and hat.
        part(g, ox, oy, scale, 8, 8, 8, 8, 4, 0, false);
        part(g, ox, oy, scale, 40, 8, 8, 8, 4, 0, false);
        // Body and jacket.
        part(g, ox, oy, scale, 20, 20, 8, 12, 4, 8, false);
        if (modern) part(g, ox, oy, scale, 20, 36, 8, 12, 4, 8, false);
        // The player's right arm and leg are on the left of the picture.
        part(g, ox, oy, scale, 44, 20, arm, 12, 4 - arm, 8, false);
        if (modern) part(g, ox, oy, scale, 44, 36, arm, 12, 4 - arm, 8, false);
        part(g, ox, oy, scale, 4, 20, 4, 12, 4, 20, false);
        if (modern) part(g, ox, oy, scale, 4, 36, 4, 12, 4, 20, false);
        if (modern) {
            part(g, ox, oy, scale, 36, 52, arm, 12, 12, 8, false);
            part(g, ox, oy, scale, 52, 52, arm, 12, 12, 8, false);
            part(g, ox, oy, scale, 20, 52, 4, 12, 8, 20, false);
            part(g, ox, oy, scale, 4, 52, 4, 12, 8, 20, false);
        } else {
            part(g, ox, oy, scale, 44, 20, arm, 12, 12, 8, true);
            part(g, ox, oy, scale, 4, 20, 4, 12, 8, 20, true);
        }
        g.dispose();
    }

    /** Draws the skin area (sx, sy, w, h) at grid cell (gx, gy), mirrored if asked. */
    private void part(Graphics2D g, int ox, int oy, int scale, int sx, int sy, int w, int h, int gx, int gy, boolean mirror) {
        int dx = ox + gx * scale;
        int dy = oy + gy * scale;
        if (mirror) {
            g.drawImage(skin, dx + w * scale, dy, dx, dy + h * scale, sx, sy, sx + w, sy + h, null);
        } else {
            g.drawImage(skin, dx, dy, dx + w * scale, dy + h * scale, sx, sy, sx + w, sy + h, null);
        }
    }
}

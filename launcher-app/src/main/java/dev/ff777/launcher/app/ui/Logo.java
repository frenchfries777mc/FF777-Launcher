package dev.ff777.launcher.app.ui;

import javax.swing.JComponent;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** The FF777 wordmark: "FF" white and "777" gold on a navy pill, with "Launcher" beside it. */
public class Logo extends JComponent {
    public Logo() {
        setOpaque(false);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(200, 40);
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, 40);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Theme.antialias(g);
        g.setFont(Theme.bold(20f));
        FontMetrics fm = g.getFontMetrics();
        int ff = fm.stringWidth("FF");
        int sevens = fm.stringWidth("777");
        int pillW = ff + sevens + 24;
        int h = getHeight();
        g.setColor(Theme.BLUE_900);
        g.fill(new RoundRectangle2D.Float(0, 0, pillW, h, 14, 14));
        int baseline = (h - fm.getHeight()) / 2 + fm.getAscent();
        g.setColor(Theme.ON_ACCENT);
        g.drawString("FF", 12, baseline);
        g.setColor(Theme.GOLD_300);
        g.drawString("777", 12 + ff, baseline);
        g.setFont(Theme.semiBold(15f));
        g.setColor(Theme.INK);
        FontMetrics fm2 = g.getFontMetrics();
        g.drawString("Launcher", pillW + 10, (h - fm2.getHeight()) / 2 + fm2.getAscent());
        g.dispose();
    }

    /** Window icons in a few sizes: navy square, white "F", gold "7". */
    public static List<Image> windowIcons() {
        List<Image> icons = new ArrayList<>();
        for (int size : new int[]{16, 32, 48, 64, 128, 256}) {
            BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            Theme.antialias(g);
            g.setColor(Theme.BLUE_900);
            g.fill(new RoundRectangle2D.Float(0, 0, size, size, size * 0.42f, size * 0.42f));
            g.setFont(Theme.bold(size * 0.56f));
            FontMetrics fm = g.getFontMetrics();
            int w = fm.stringWidth("F7");
            int x = (size - w) / 2;
            int y = (size - fm.getHeight()) / 2 + fm.getAscent();
            g.setColor(Theme.ON_ACCENT);
            g.drawString("F", x, y);
            g.setColor(Theme.GOLD_300);
            g.drawString("7", x + fm.stringWidth("F"), y);
            g.dispose();
            icons.add(img);
        }
        return icons;
    }
}

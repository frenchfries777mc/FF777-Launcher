package dev.ff777.launcher.app.ui;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;

/** A small pill label, e.g. "Fabric" or "Sodium". */
public class Chip extends JComponent {
    private final String text;
    private final Color fill;
    private final Color textColor;
    private final Color dot;

    public Chip(String text, Color fill, Color textColor) {
        this(text, fill, textColor, null);
    }

    /** @param dot color of a status dot drawn before the text, or null */
    public Chip(String text, Color fill, Color textColor, Color dot) {
        this.text = text;
        this.fill = fill;
        this.textColor = textColor;
        this.dot = dot;
        setFont(Theme.semiBold(12f));
        setOpaque(false);
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        return new Dimension(fm.stringWidth(text) + 20 + (dot != null ? 12 : 0), 24);
    }

    @Override
    public Dimension getMaximumSize() {
        return getPreferredSize();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Theme.antialias(g);
        int h = getHeight();
        g.setColor(fill);
        g.fill(new RoundRectangle2D.Float(0, 0, getWidth(), h, h, h));
        int x = 10;
        if (dot != null) {
            g.setColor(dot);
            g.fillOval(x, h / 2 - 3, 6, 6);
            x += 12;
        }
        g.setFont(getFont());
        g.setColor(textColor);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, x, (h - fm.getHeight()) / 2 + fm.getAscent());
        g.dispose();
    }
}

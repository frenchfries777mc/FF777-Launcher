package dev.ff777.launcher.app.ui;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.geom.RoundRectangle2D;

/** A panel with a rounded background, optional border and optional vertical gradient. */
public class RoundedPanel extends JPanel {
    private Color fill;
    private Color fill2;
    private Color border;
    private int radius = Theme.RADIUS;

    public RoundedPanel(LayoutManager layout, Color fill, Color border) {
        super(layout);
        this.fill = fill;
        this.border = border;
        setOpaque(false);
    }

    /** Diagonal gradient from {@code top} to {@code bottom}. */
    public RoundedPanel gradient(Color top, Color bottom) {
        this.fill = top;
        this.fill2 = bottom;
        return this;
    }

    public RoundedPanel radius(int radius) {
        this.radius = radius;
        return this;
    }

    public void setColors(Color fill, Color border) {
        this.fill = fill;
        this.fill2 = null;
        this.border = border;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Theme.antialias(g);
        float w = getWidth();
        float h = getHeight();
        RoundRectangle2D shape = new RoundRectangle2D.Float(0, 0, w, h, radius * 2f, radius * 2f);
        if (fill != null) {
            if (fill2 != null) g.setPaint(new GradientPaint(0, 0, fill, w, h, fill2));
            else g.setColor(fill);
            g.fill(shape);
        }
        if (border != null) {
            g.setColor(border);
            g.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 1, h - 1, radius * 2f, radius * 2f));
        }
        g.dispose();
        super.paintComponent(g0);
    }
}

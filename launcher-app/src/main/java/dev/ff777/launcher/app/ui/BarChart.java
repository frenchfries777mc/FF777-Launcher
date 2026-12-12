package dev.ff777.launcher.app.ui;

import javax.swing.ToolTipManager;
import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.util.List;
import java.util.function.LongFunction;

/**
 * A plain vertical bar chart for one series: one hue, bars rounded only at the top and anchored to the baseline, a 2px
 * gap between bars, a quiet grid and a tooltip with the exact value for each bar.
 */
public final class BarChart extends javax.swing.JPanel {
    public record Bar(String label, String tooltipLabel, long value) {
    }

    private int left = 58;
    private static final int BOTTOM = 26;
    private static final int TOP = 10;

    private List<Bar> bars = List.of();
    private LongFunction<String> format = Long::toString;
    private int hovered = -1;

    public BarChart() {
        super(null);
        setPreferredSize(new Dimension(600, 240));
        setOpaque(false);
        ToolTipManager.sharedInstance().registerComponent(this);
        addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int i = barAt(e.getX());
                if (i != hovered) {
                    hovered = i;
                    repaint();
                }
            }
        });
        addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseExited(MouseEvent e) {
                hovered = -1;
                repaint();
            }
        });
    }

    public void setData(List<Bar> bars, LongFunction<String> format) {
        this.bars = List.copyOf(bars);
        this.format = format;
        hovered = -1;
        StringBuilder description = new StringBuilder();
        for (Bar b : bars) if (b.value() > 0) description.append(b.tooltipLabel()).append(": ").append(format.apply(b.value())).append(". ");
        getAccessibleContext().setAccessibleDescription(description.toString());
        repaint();
    }

    private long max() {
        long max = 0;
        for (Bar b : bars) max = Math.max(max, b.value());
        return max;
    }

    /** A round axis maximum in seconds: four steps of 5, 10, 15 or 30 minutes, or whole hours. */
    private static long niceMax(long seconds) {
        long minutes = Math.max(1, (seconds + 59) / 60);
        long[] steps = {5, 10, 15, 30, 60, 120, 180, 240, 360, 480, 720, 1440};
        for (long step : steps) {
            if (step * 4 >= minutes) return step * 4 * 60;
        }
        return ((minutes + 5759) / 5760) * 5760 * 60;
    }

    private int barAt(int x) {
        if (bars.isEmpty()) return -1;
        double slot = (getWidth() - left - 8) / (double) bars.size();
        int i = (int) Math.floor((x - left) / slot);
        return i >= 0 && i < bars.size() ? i : -1;
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        int i = barAt(e.getX());
        if (i < 0) return null;
        Bar b = bars.get(i);
        return b.tooltipLabel() + "  ·  " + format.apply(b.value());
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Theme.antialias(g);
        int w = getWidth();
        int h = getHeight();
        int plotW;
        int plotH = h - TOP - BOTTOM;
        long axisMax = niceMax(max());
        g.setFont(Theme.regular(11.5f));
        FontMetrics fm = g.getFontMetrics();
        int widest = 0;
        for (int i = 1; i <= 4; i++) widest = Math.max(widest, fm.stringWidth(format.apply(axisMax * i / 4)));
        left = widest + 16;
        plotW = w - left - 8;
        // Grid: four quiet lines with their values on the left.
        for (int i = 0; i <= 4; i++) {
            int y = TOP + plotH - plotH * i / 4;
            g.setColor(i == 0 ? Theme.LINE_STRONG : Theme.LINE);
            g.setStroke(new BasicStroke(1f));
            g.drawLine(left, y, w - 8, y);
            String label = i == 0 ? "0" : format.apply(axisMax * i / 4);
            g.setColor(Theme.INK_MUTED);
            g.drawString(label, left - 8 - fm.stringWidth(label), y + fm.getAscent() / 2 - 1);
        }
        if (bars.isEmpty()) {
            g.dispose();
            return;
        }
        double slot = plotW / (double) bars.size();
        double barW = Math.max(1, Math.min(36, slot - 2));
        int every = Math.max(1, (int) Math.ceil(bars.size() / Math.max(1.0, plotW / 56.0)));
        for (int i = 0; i < bars.size(); i++) {
            Bar b = bars.get(i);
            double x = left + i * slot + (slot - barW) / 2;
            if (i == hovered) {
                g.setColor(Theme.alpha(Theme.BLUE_500, 28));
                g.fillRect((int) (left + i * slot), TOP, (int) Math.ceil(slot), plotH);
            }
            if (b.value() > 0) {
                double bh = Math.max(2, plotH * (double) b.value() / axisMax);
                double top = TOP + plotH - bh;
                double r = Math.min(4, Math.min(barW / 2, bh));
                Path2D p = new Path2D.Double();
                p.moveTo(x, TOP + plotH);
                p.lineTo(x, top + r);
                p.quadTo(x, top, x + r, top);
                p.lineTo(x + barW - r, top);
                p.quadTo(x + barW, top, x + barW, top + r);
                p.lineTo(x + barW, TOP + plotH);
                p.closePath();
                g.setColor(Theme.BLUE_500);
                g.fill(p);
            }
            if (i % every == 0 || i == bars.size() - 1 && bars.size() <= 12) {
                g.setColor(Theme.INK_MUTED);
                String label = b.label();
                int lx = (int) (left + i * slot + slot / 2 - fm.stringWidth(label) / 2.0);
                g.drawString(label, Math.max(left - 4, Math.min(w - fm.stringWidth(label), lx)), h - 8);
            }
        }
        g.dispose();
    }
}

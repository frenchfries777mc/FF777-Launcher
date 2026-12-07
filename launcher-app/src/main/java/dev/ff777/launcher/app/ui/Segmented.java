package dev.ff777.launcher.app.ui;

import javax.accessibility.AccessibleRole;
import javax.swing.JComponent;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/** A row of mutually exclusive tabs in a rounded track. Arrow keys move the selection. */
public final class Segmented extends JComponent {
    private final List<String> labels = new ArrayList<>();
    private int selected;
    private int hover = -1;
    private IntConsumer listener = i -> { };

    public Segmented(String... labels) {
        this.labels.addAll(List.of(labels));
        setFont(Theme.semiBold(13f));
        setFocusable(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                int i = indexAt(e.getX());
                if (i >= 0) select(i, true);
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                int i = indexAt(e.getX());
                if (i != hover) {
                    hover = i;
                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hover = -1;
                repaint();
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_LEFT && selected > 0) select(selected - 1, true);
                if (e.getKeyCode() == KeyEvent.VK_RIGHT && selected < Segmented.this.labels.size() - 1) select(selected + 1, true);
            }
        });
        addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent e) {
                repaint();
            }

            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                repaint();
            }
        });
    }

    public void onChange(IntConsumer listener) {
        this.listener = listener;
    }

    public int selected() {
        return selected;
    }

    public void select(int index, boolean notify) {
        if (index < 0 || index >= labels.size()) return;
        boolean changed = index != selected;
        selected = index;
        repaint();
        getAccessibleContext().setAccessibleName(labels.get(index));
        if (notify && changed) listener.accept(index);
    }

    public void setLabel(int index, String label) {
        labels.set(index, label);
        revalidate();
        repaint();
    }

    private int segmentWidth(FontMetrics fm, int i) {
        return fm.stringWidth(labels.get(i)) + 32;
    }

    private int indexAt(int x) {
        FontMetrics fm = getFontMetrics(getFont());
        int pos = 4;
        for (int i = 0; i < labels.size(); i++) {
            int w = segmentWidth(fm, i);
            if (x >= pos && x < pos + w) return i;
            pos += w;
        }
        return -1;
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        int w = 8;
        for (int i = 0; i < labels.size(); i++) w += segmentWidth(fm, i);
        return new Dimension(w, 38);
    }

    @Override
    public Dimension getMaximumSize() {
        return getPreferredSize();
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Theme.antialias(g);
        int h = getHeight();
        g.setColor(Theme.WHITE_1);
        g.fill(new RoundRectangle2D.Float(0, 0, getWidth(), h, 12, 12));
        g.setColor(Theme.LINE);
        g.draw(new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1, h - 1, 12, 12));
        g.setFont(getFont());
        FontMetrics fm = g.getFontMetrics();
        int x = 4;
        for (int i = 0; i < labels.size(); i++) {
            int w = segmentWidth(fm, i);
            if (i == selected) {
                g.setColor(Theme.WHITE);
                g.fill(new RoundRectangle2D.Float(x, 4, w, h - 8, 9, 9));
                g.setColor(Theme.LINE);
                g.draw(new RoundRectangle2D.Float(x + 0.5f, 4.5f, w - 1, h - 9, 9, 9));
                if (isFocusOwner() && KeyboardFocus.visible()) {
                    g.setColor(Theme.BLUE_300);
                    g.setStroke(new java.awt.BasicStroke(2f));
                    g.draw(new RoundRectangle2D.Float(x + 1, 5, w - 2, h - 10, 9, 9));
                    g.setStroke(new java.awt.BasicStroke(1f));
                }
            } else if (i == hover) {
                g.setColor(Theme.alpha(Theme.LINE, 140));
                g.fill(new RoundRectangle2D.Float(x, 4, w, h - 8, 9, 9));
            }
            g.setColor(i == selected ? Theme.BLUE_700 : Theme.INK_MUTED);
            g.drawString(labels.get(i), x + 16, (h - fm.getHeight()) / 2 + fm.getAscent());
            x += w;
        }
        g.dispose();
    }

    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJComponent() {
                @Override
                public AccessibleRole getAccessibleRole() {
                    return AccessibleRole.PAGE_TAB_LIST;
                }
            };
        }
        return accessibleContext;
    }
}

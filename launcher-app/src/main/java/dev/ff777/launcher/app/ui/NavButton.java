package dev.ff777.launcher.app.ui;

import javax.swing.JPanel;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/** Sidebar navigation entry: icon + label, blue tint and gold marker when selected. */
public class NavButton extends JPanel {
    private final Icons.Kind icon;
    private String text;
    private boolean selected;
    private boolean hover;
    private final Runnable action;

    public NavButton(Icons.Kind icon, String text, Runnable action) {
        this.icon = icon;
        this.text = text;
        this.action = action;
        setOpaque(false);
        setFont(Theme.semiBold(14f));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setFocusable(true);
        getAccessibleContext().setAccessibleName(text);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hover = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hover = false;
                repaint();
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                NavButton.this.action.run();
            }
        });
        addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(java.awt.event.KeyEvent e) {
                if (e.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER || e.getKeyCode() == java.awt.event.KeyEvent.VK_SPACE) {
                    NavButton.this.action.run();
                }
            }
        });
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(200, 42);
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, 42);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Theme.antialias(g);
        int w = getWidth();
        int h = getHeight();
        if (selected) {
            g.setColor(Theme.BLUE_50);
            g.fill(new RoundRectangle2D.Float(0, 0, w, h, 20, 20));
            g.setColor(Theme.GOLD_500);
            g.fill(new RoundRectangle2D.Float(0, 10, 4, h - 20, 4, 4));
        } else if (hover) {
            g.setColor(Theme.LINE);
            g.fill(new RoundRectangle2D.Float(0, 0, w, h, 20, 20));
        }
        java.awt.Color fg = selected ? Theme.BLUE_700 : Theme.INK;
        Icons.of(icon, 20, selected ? Theme.BLUE_500 : Theme.INK_MUTED).paintIcon(this, g, 16, (h - 20) / 2);
        g.setFont(getFont());
        g.setColor(fg);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, 48, (h - fm.getHeight()) / 2 + fm.getAscent());
        if (isFocusOwner() && KeyboardFocus.visible()) {
            g.setColor(Theme.BLUE_300);
            g.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 1, h - 1, 20, 20));
        }
        g.dispose();
    }
}

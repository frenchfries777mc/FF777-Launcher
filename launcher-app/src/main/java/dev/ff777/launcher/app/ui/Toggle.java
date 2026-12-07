package dev.ff777.launcher.app.ui;

import javax.swing.JToggleButton;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

/** An on/off switch. Space toggles it when focused, like any toggle button. */
public final class Toggle extends JToggleButton {
    public Toggle(boolean on, String accessibleName) {
        super("", on);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        getAccessibleContext().setAccessibleName(accessibleName);
        setToolTipText(accessibleName);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(40, 24);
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
        int y = (getHeight() - 22) / 2;
        boolean on = isSelected();
        java.awt.Color track = on ? Theme.BLUE_500 : Theme.LINE;
        if (!isEnabled()) track = on ? Theme.BLUE_300 : Theme.WHITE_1;
        else if (getModel().isRollover()) track = on ? Theme.BLUE_700 : new java.awt.Color(0xCBD5E1);
        g.setColor(track);
        g.fill(new RoundRectangle2D.Float(1, y, 38, 22, 22, 22));
        if (isFocusOwner() && KeyboardFocus.visible()) {
            g.setColor(Theme.BLUE_300);
            g.setStroke(new java.awt.BasicStroke(2f));
            g.draw(new RoundRectangle2D.Float(0, y - 1, 40, 24, 24, 24));
        }
        g.setColor(Theme.WHITE);
        g.fill(new Ellipse2D.Float(on ? 19 : 3, y + 2, 18, 18));
        g.dispose();
    }
}

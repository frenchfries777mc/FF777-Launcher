package dev.ff777.launcher.app.ui;

import javax.swing.Icon;
import javax.swing.JButton;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;

/**
 * A flat, rounded button in one of the FF777 styles. Gold buttons always use dark ink text: gold is never used as
 * text color on white (contrast rule, PLAN §3.1).
 */
public class FButton extends JButton {
    public enum Style {
        /** Blue fill, white text: the normal main action. */
        PRIMARY,
        /** Gold fill, ink text: PLAY and other headline actions. */
        ACCENT,
        /** White with a border: secondary actions. */
        GHOST,
        /** No border until hovered: toolbar actions. */
        SUBTLE,
        /** Red text, for deleting. */
        DANGER
    }

    private Style style;
    private int radius = 10;

    public FButton(String text, Style style) {
        this(text, null, style);
    }

    public FButton(String text, Icon icon, Style style) {
        super(text, icon);
        this.style = style;
        setFocusPainted(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setFont(Theme.semiBold(14f));
        setIconTextGap(8);
        setMargin(new java.awt.Insets(0, 16, 0, 16));
        updateForeground();
    }

    public FButton radius(int radius) {
        this.radius = radius;
        return this;
    }

    public void setStyle(Style style) {
        this.style = style;
        updateForeground();
        repaint();
    }

    private void updateForeground() {
        switch (style) {
            case PRIMARY -> setForeground(Theme.ON_ACCENT);
            case ACCENT -> setForeground(Theme.INK);
            case DANGER -> setForeground(Theme.DANGER);
            default -> setForeground(Theme.INK);
        }
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension d = super.getPreferredSize();
        if (isPreferredSizeSet()) return d; // icon-only buttons choose their own size
        return new Dimension(Math.max(d.width, 84), Math.max(d.height, 38));
    }

    /** Box layouts cap components at their maximum size; without this the button would shrink to its text. */
    @Override
    public Dimension getMaximumSize() {
        return isMaximumSizeSet() ? super.getMaximumSize() : getPreferredSize();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Theme.antialias(g);
        boolean enabled = isEnabled();
        Color fill = null;
        Color border = null;
        // State comes from the ButtonModel: it is reset before the action runs, so a modal dialog opened by the
        // action cannot leave the button looking pressed.
        boolean hover = getModel().isRollover();
        boolean pressed = getModel().isPressed() && getModel().isArmed();
        switch (style) {
            case PRIMARY -> fill = !enabled ? Theme.BLUE_300 : pressed ? Theme.BLUE_900 : hover ? Theme.BLUE_700 : Theme.BLUE_500;
            case ACCENT -> fill = !enabled ? Theme.alpha(Theme.GOLD_500, 110) : pressed ? Theme.GOLD_600 : hover ? Theme.GOLD_300 : Theme.GOLD_500;
            case GHOST -> {
                fill = pressed ? Theme.LINE : hover ? Theme.WHITE_1 : Theme.WHITE;
                border = hover ? Theme.BLUE_300 : Theme.LINE;
            }
            case SUBTLE, DANGER -> fill = pressed ? Theme.LINE : hover ? Theme.WHITE_1 : null;
        }
        float w = getWidth();
        float h = getHeight();
        if (fill != null) {
            g.setColor(fill);
            g.fill(new RoundRectangle2D.Float(0, 0, w, h, radius * 2f, radius * 2f));
        }
        if (border != null) {
            g.setColor(border);
            g.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 1, h - 1, radius * 2f, radius * 2f));
        }
        if (isFocusOwner() && KeyboardFocus.visible()) {
            g.setColor(Theme.BLUE_300);
            g.setStroke(new java.awt.BasicStroke(2f));
            g.draw(new RoundRectangle2D.Float(1f, 1f, w - 2, h - 2, radius * 2f, radius * 2f));
        }
        g.dispose();
        // Disabled text colour is painted by FlatLaf itself; changing the foreground here would repaint forever.
        super.paintComponent(g0);
    }

    /** Width a text needs in this button's font, for layouts that size buttons by their label. */
    public int textWidth() {
        FontMetrics fm = getFontMetrics(getFont());
        return fm.stringWidth(getText());
    }
}

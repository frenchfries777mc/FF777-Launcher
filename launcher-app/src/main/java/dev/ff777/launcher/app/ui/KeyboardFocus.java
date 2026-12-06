package dev.ff777.launcher.app.ui;

import java.awt.AWTEvent;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;

/**
 * Remembers whether the user is currently driving the UI with the keyboard, so custom components draw their
 * focus ring only then (like browsers' :focus-visible). Mouse users never see a stray ring.
 */
public final class KeyboardFocus {
    private static volatile boolean keyboard;
    private static boolean installed;

    private KeyboardFocus() {
    }

    public static synchronized void install() {
        if (installed) return;
        installed = true;
        Toolkit.getDefaultToolkit().addAWTEventListener(event -> {
            boolean before = keyboard;
            if (event.getID() == KeyEvent.KEY_PRESSED) keyboard = true;
            else if (event.getID() == MouseEvent.MOUSE_PRESSED) keyboard = false;
            if (before != keyboard && event.getSource() instanceof java.awt.Component c) {
                java.awt.Window w = javax.swing.SwingUtilities.getWindowAncestor(c);
                if (w != null) w.repaint();
            }
        }, AWTEvent.KEY_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK);
    }

    /** True when the focus ring should be visible. */
    public static boolean visible() {
        return keyboard;
    }
}

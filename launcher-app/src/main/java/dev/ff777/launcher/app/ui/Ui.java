package dev.ff777.launcher.app.ui;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Font;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** Small layout helpers shared by the pages. */
public final class Ui {
    private Ui() {
    }

    public static JLabel label(String text, Font font, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(font);
        label.setForeground(color);
        return label;
    }

    /** Wraps text in HTML so a label can break lines inside {@code width} pixels. */
    public static JLabel wrapped(String text, Font font, Color color, int width) {
        String escaped = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
        return label("<html><div style='width:" + width + "px'>" + escaped + "</div></html>", font, color);
    }

    /** Page title with an optional subtitle on the left and an optional component on the right. */
    public static JComponent header(String title, String subtitle, JComponent right) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setOpaque(false);
        JPanel texts = new JPanel();
        texts.setOpaque(false);
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        JLabel t = label(title, Theme.bold(24f), Theme.INK);
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        texts.add(t);
        if (subtitle != null) {
            texts.add(Box.createVerticalStrut(4));
            JLabel s = label(subtitle, Theme.regular(14f), Theme.INK_MUTED);
            s.setAlignmentX(Component.LEFT_ALIGNMENT);
            texts.add(s);
        }
        panel.add(texts, BorderLayout.WEST);
        if (right != null) {
            JPanel r = new JPanel(new BorderLayout());
            r.setOpaque(false);
            r.add(right, BorderLayout.SOUTH);
            panel.add(r, BorderLayout.EAST);
        }
        panel.setBorder(BorderFactory.createEmptyBorder(0, 0, 20, 0));
        return panel;
    }

    public static JPanel row(int gap, JComponent... items) {
        JPanel row = new JPanel();
        row.setOpaque(false);
        row.setLayout(new BoxLayout(row, BoxLayout.X_AXIS));
        for (int i = 0; i < items.length; i++) {
            if (i > 0) row.add(Box.createHorizontalStrut(gap));
            row.add(items[i]);
        }
        return row;
    }

    public static JPanel transparent(java.awt.LayoutManager layout) {
        JPanel p = new JPanel(layout);
        p.setOpaque(false);
        return p;
    }

    /** Opens a folder in the system file manager, creating it first. Runs off the event thread. */
    public static void openFolder(Path dir) {
        Thread t = new Thread(() -> {
            try {
                Files.createDirectories(dir);
                File file = dir.toFile();
                if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                    Desktop.getDesktop().open(file);
                } else if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("linux")) {
                    new ProcessBuilder("xdg-open", file.getAbsolutePath()).start();
                }
            } catch (Exception ignored) {
                // Nothing useful to do if the desktop cannot open folders.
            }
        }, "ff777-open-folder");
        t.setDaemon(true);
        t.start();
    }
}

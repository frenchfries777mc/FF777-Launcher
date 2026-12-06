package dev.ff777.launcher.app.ui;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.UIManager;
import javax.swing.plaf.FontUIResource;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

/** Design tokens from docs/PLAN.md §3 and the look-and-feel setup. */
public final class Theme {
    public static final Color WHITE = new Color(0xFFFFFF);
    public static final Color WHITE_1 = new Color(0xF4F7FB);
    public static final Color LINE = new Color(0xE2E8F0);
    public static final Color INK = new Color(0x0F172A);
    public static final Color INK_MUTED = new Color(0x64748B);
    public static final Color BLUE_50 = new Color(0xEAF0FD);
    public static final Color BLUE_300 = new Color(0x93B4FF);
    public static final Color BLUE_500 = new Color(0x2563EB);
    public static final Color BLUE_700 = new Color(0x1D4ED8);
    public static final Color BLUE_900 = new Color(0x0B1B3F);
    public static final Color GOLD_300 = new Color(0xFFD25A);
    public static final Color GOLD_500 = new Color(0xE0A100);
    public static final Color GOLD_600 = new Color(0xC98F00);
    public static final Color DANGER = new Color(0xDC2626);
    public static final Color SUCCESS = new Color(0x16A34A);

    public static final int RADIUS = 12;

    private static Font regular;
    private static Font semiBold;
    private static Font bold;

    private Theme() {
    }

    public static void install() {
        regular = load("Pretendard-Regular.otf", Font.PLAIN);
        semiBold = load("Pretendard-SemiBold.otf", Font.BOLD);
        bold = load("Pretendard-Bold.otf", Font.BOLD);

        FlatLaf.setGlobalExtraDefaults(Map.of(
                "@accentColor", "#2563EB",
                "@background", "#FFFFFF"));
        FlatLightLaf.setup();

        UIManager.put("defaultFont", new FontUIResource(regular.deriveFont(14f)));
        UIManager.put("Component.arc", 10);
        UIManager.put("Button.arc", 10);
        UIManager.put("TextComponent.arc", 10);
        UIManager.put("ProgressBar.arc", 8);
        UIManager.put("ProgressBar.foreground", BLUE_500);
        UIManager.put("ProgressBar.background", LINE);
        UIManager.put("Component.focusColor", BLUE_500);
        UIManager.put("Component.borderColor", LINE);
        UIManager.put("Component.focusWidth", 1);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.thumbInsets", new java.awt.Insets(2, 2, 2, 2));
        UIManager.put("ScrollBar.width", 10);
        UIManager.put("ScrollBar.track", WHITE);
        UIManager.put("ScrollPane.border", javax.swing.BorderFactory.createEmptyBorder());
        UIManager.put("CheckBox.icon.selectedBackground", BLUE_500);
        UIManager.put("CheckBox.icon.checkmarkColor", WHITE);
        UIManager.put("ToolTip.background", INK);
        UIManager.put("ToolTip.foreground", WHITE);
        UIManager.put("OptionPane.background", WHITE);
        UIManager.put("Panel.background", WHITE);
        UIManager.put("TitlePane.unifiedBackground", true);
    }

    private static Font load(String file, int fallbackStyle) {
        try (InputStream in = Theme.class.getResourceAsStream("/dev/ff777/launcher/app/fonts/" + file)) {
            if (in != null) {
                Font font = Font.createFont(Font.TRUETYPE_FONT, in);
                GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(font);
                return font;
            }
        } catch (IOException | FontFormatException e) {
            // Fall back to the system font below.
        }
        return new Font(Font.SANS_SERIF, fallbackStyle, 14);
    }

    public static Font regular(float size) {
        return regular.deriveFont(size);
    }

    public static Font semiBold(float size) {
        return semiBold.deriveFont(size);
    }

    public static Font bold(float size) {
        return bold.deriveFont(size);
    }

    public static Font mono(float size) {
        return new Font(Font.MONOSPACED, Font.PLAIN, Math.round(size));
    }

    public static Color alpha(Color c, int alpha) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha);
    }

    public static void antialias(java.awt.Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    }
}

package dev.ff777.launcher.app.ui;

import com.formdev.flatlaf.FlatDarkLaf;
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

/**
 * Design tokens from docs/PLAN.md §3 and the look-and-feel setup. The tokens are set once by {@link #install} for the
 * light (default) or dark theme, before any window is built, so they are not final; nothing else may change them.
 *
 * <p>Naming follows the light theme: {@code WHITE} is the page background and {@code INK} the main text, in both
 * themes. Text or icons on a blue, gold or navy fill use {@link #ON_ACCENT}, which stays white.
 */
public final class Theme {
    public static Color WHITE;
    public static Color WHITE_1;
    public static Color LINE;
    public static Color INK;
    public static Color INK_MUTED;
    public static Color BLUE_50;
    public static Color BLUE_300;
    /** A switch track under the pointer, and other lines that need more weight than LINE. */
    public static Color LINE_STRONG;
    public static Color BLUE_500;
    public static Color BLUE_700;
    public static Color BLUE_900;
    public static Color GOLD_300;
    public static Color GOLD_500;
    public static Color GOLD_600;
    public static Color DANGER;
    public static Color SUCCESS;

    /** Text and icons on blue, gold or navy fills (buttons, chips, the home banner): white in both themes. */
    public static final Color ON_ACCENT = new Color(0xFFFFFF);
    /** Second colour of the home banner gradient. */
    public static Color HERO_2;
    /** Readable text in the gold, green and red families (badges, compatibility notes). */
    public static Color GOLD_TEXT;
    public static Color SUCCESS_TEXT;
    public static Color DANGER_TEXT;
    /** Light background tint of an error card. */
    public static Color DANGER_BG;
    /** Warning banner: background, icon and text. */
    public static Color WARN_BG;
    public static Color WARN_ICON;
    public static Color WARN_TEXT;

    private static boolean dark;

    static {
        tokens(false);
    }

    public static final int RADIUS = 12;

    private static Font regular;
    private static Font semiBold;
    private static Font bold;

    private Theme() {
    }

    /** True when the dark theme was installed. */
    public static boolean dark() {
        return dark;
    }

    private static void tokens(boolean darkTheme) {
        dark = darkTheme;
        if (!darkTheme) {
            WHITE = new Color(0xFFFFFF);
            WHITE_1 = new Color(0xF4F7FB);
            LINE = new Color(0xE2E8F0);
            LINE_STRONG = new Color(0xCBD5E1);
            INK = new Color(0x0F172A);
            INK_MUTED = new Color(0x64748B);
            BLUE_50 = new Color(0xEAF0FD);
            BLUE_300 = new Color(0x93B4FF);
            BLUE_500 = new Color(0x2563EB);
            BLUE_700 = new Color(0x1D4ED8);
            BLUE_900 = new Color(0x0B1B3F);
            GOLD_300 = new Color(0xFFD25A);
            GOLD_500 = new Color(0xE0A100);
            GOLD_600 = new Color(0xC98F00);
            DANGER = new Color(0xDC2626);
            SUCCESS = new Color(0x16A34A);
            HERO_2 = new Color(0x1E3A8A);
            GOLD_TEXT = new Color(0x854D0E);
            SUCCESS_TEXT = new Color(0x166534);
            DANGER_TEXT = new Color(0x991B1B);
            DANGER_BG = new Color(0xFEF2F2);
            WARN_BG = new Color(0xFFF8E1);
            WARN_ICON = new Color(0x92400E);
            WARN_TEXT = new Color(0x78350F);
        } else {
            // Navy-tinted greys keep the brand feel; every text colour stays at 4.5:1 or more on WHITE and WHITE_1.
            WHITE = new Color(0x0E1525);
            WHITE_1 = new Color(0x172034);
            LINE = new Color(0x2A3652);
            LINE_STRONG = new Color(0x3B4A6B);
            INK = new Color(0xE6EBF4);
            INK_MUTED = new Color(0x9AA8BD);
            BLUE_50 = new Color(0x1A2B4F);
            BLUE_300 = new Color(0x93B4FF);
            BLUE_500 = new Color(0x4F8BF7);
            BLUE_700 = new Color(0x2563EB);
            BLUE_900 = new Color(0x0B1B3F);
            GOLD_300 = new Color(0xFFD25A);
            GOLD_500 = new Color(0xE0A100);
            GOLD_600 = new Color(0xC98F00);
            DANGER = new Color(0xF87171);
            SUCCESS = new Color(0x4ADE80);
            HERO_2 = new Color(0x1E3A8A);
            GOLD_TEXT = new Color(0xFCD34D);
            SUCCESS_TEXT = new Color(0x86EFAC);
            DANGER_TEXT = new Color(0xFCA5A5);
            DANGER_BG = new Color(0x2A1418);
            WARN_BG = new Color(0x2B2410);
            WARN_ICON = new Color(0xFBBF24);
            WARN_TEXT = new Color(0xFDE68A);
        }
    }

    /** Light theme (the default). */
    public static void install() {
        install(false);
    }

    /** Sets the tokens for the light or dark theme and installs FlatLaf. Call once, before any window is made. */
    public static void install(boolean darkTheme) {
        tokens(darkTheme);
        loadFonts();

        FlatLaf.setGlobalExtraDefaults(Map.of(
                "@accentColor", hex(BLUE_500),
                "@background", hex(WHITE)));
        if (darkTheme) FlatDarkLaf.setup();
        else FlatLightLaf.setup();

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
        UIManager.put("CheckBox.icon.checkmarkColor", ON_ACCENT);
        UIManager.put("ToolTip.background", INK);
        UIManager.put("ToolTip.foreground", WHITE);
        if (darkTheme) {
            // Fields one step lighter than the page, so they read as fields.
            UIManager.put("TextField.background", WHITE_1);
            UIManager.put("PasswordField.background", WHITE_1);
            UIManager.put("TextArea.background", WHITE_1);
            UIManager.put("ComboBox.background", WHITE_1);
            UIManager.put("Spinner.background", WHITE_1);
            UIManager.put("Label.foreground", INK);
            UIManager.put("Separator.foreground", LINE);
        }
        UIManager.put("OptionPane.background", WHITE);
        UIManager.put("Panel.background", WHITE);
        UIManager.put("TitlePane.unifiedBackground", true);
    }

    /** Loads the bundled fonts; {@link #install} does this, and the icon export calls it alone, without a look and feel. */
    static void loadFonts() {
        regular = load("Pretendard-Regular.otf", Font.PLAIN);
        semiBold = load("Pretendard-SemiBold.otf", Font.BOLD);
        bold = load("Pretendard-Bold.otf", Font.BOLD);
    }

    private static String hex(Color c) {
        return String.format("#%06X", c.getRGB() & 0xFFFFFF);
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

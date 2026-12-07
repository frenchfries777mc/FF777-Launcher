package dev.ff777.launcher.app;

import dev.ff777.launcher.app.ui.FButton;
import dev.ff777.launcher.app.ui.Icons;
import dev.ff777.launcher.app.ui.RoundedPanel;
import dev.ff777.launcher.app.ui.Theme;
import dev.ff777.launcher.app.ui.Ui;
import dev.ff777.launcher.auth.AccountManager;
import dev.ff777.launcher.auth.AuthException;
import dev.ff777.launcher.auth.DeviceCode;
import dev.ff777.launcher.auth.MinecraftLogin;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.KeyStroke;
import javax.swing.Timer;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.datatransfer.StringSelection;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.net.URI;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Microsoft sign-in with a device code: the player opens the Microsoft page (in this computer's browser or on a
 * phone) and types the code shown here. The launcher never sees the password.
 */
public final class SignInDialog extends JDialog implements AppController.SignInListener {
    private final AppController controller;
    private final CardLayout cards = new CardLayout();
    private final JPanel body = new JPanel(cards);
    private final JLabel waitingText = Ui.label(" ", Theme.regular(14f), Theme.INK_MUTED);
    private final JLabel progressText = Ui.label(" ", Theme.semiBold(16f), Theme.INK);
    private final JLabel codeLabel = new JLabel(" ", JLabel.CENTER);
    private final JLabel uriLabel = Ui.label(" ", Theme.semiBold(15f), Theme.BLUE_700);
    private final JLabel errorText = Ui.wrapped(" ", Theme.regular(14f), Theme.INK, 380);
    private final FButton help = new FButton(I18n.t("signin.help"), FButton.Style.GHOST);
    private final FButton retry = new FButton(I18n.t("signin.retry"), FButton.Style.PRIMARY);
    private final FButton cancel = new FButton(I18n.t("signin.cancel"), FButton.Style.GHOST);
    private final FButton copy = new FButton(I18n.t("signin.copy"), Icons.of(Icons.Kind.COPY, 16, Theme.INK_MUTED), FButton.Style.GHOST);
    private final Timer countdown;
    private AtomicBoolean cancelled;
    private DeviceCode code;
    private String helpUrl;
    private boolean finished;

    public SignInDialog(Window owner, AppController controller) {
        super(owner, I18n.t("signin.title"), ModalityType.APPLICATION_MODAL);
        this.controller = controller;
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                close();
            }
        });
        getRootPane().registerKeyboardAction(e -> close(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.WHITE);
        root.setBorder(BorderFactory.createEmptyBorder(24, 28, 20, 28));

        JPanel head = column();
        head.add(Ui.label(I18n.t("signin.title"), Theme.bold(22f), Theme.INK));
        head.add(Box.createVerticalStrut(4));
        head.add(Ui.label(I18n.t("signin.subtitle"), Theme.regular(14f), Theme.INK_MUTED));
        head.setBorder(BorderFactory.createEmptyBorder(0, 0, 18, 0));
        root.add(head, BorderLayout.NORTH);

        body.setOpaque(false);
        body.add(center(spinner(I18n.t("signin.requesting"))), "loading");
        body.add(codePanel(), "code");
        body.add(center(spinner(null)), "progress");
        body.add(errorPanel(), "error");
        root.add(body, BorderLayout.CENTER);

        JPanel foot = Ui.transparent(new BorderLayout());
        foot.add(Ui.wrapped(I18n.t("signin.privacy"), Theme.regular(12f), Theme.INK_MUTED, 260), BorderLayout.CENTER);
        JPanel buttons = Ui.transparent(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        help.setVisible(false);
        help.addActionListener(e -> open(helpUrl));
        retry.setVisible(false);
        retry.addActionListener(e -> start());
        cancel.addActionListener(e -> close());
        buttons.add(help);
        buttons.add(cancel);
        buttons.add(retry);
        foot.add(buttons, BorderLayout.EAST);
        foot.setBorder(BorderFactory.createEmptyBorder(16, 0, 0, 0));
        root.add(foot, BorderLayout.SOUTH);
        setContentPane(root);

        countdown = new Timer(1000, e -> updateCountdown());
        setSize(560, 500);
        setMinimumSize(new Dimension(520, 480));
        setLocationRelativeTo(owner);
        start();
    }

    private void start() {
        finished = false;
        retry.setVisible(false);
        help.setVisible(false);
        cancel.setText(I18n.t("signin.cancel"));
        cards.show(body, "loading");
        if (controller.accounts == null) {
            failed(I18n.t("auth.unavailable"), AuthException.Reason.SERVICE_ERROR);
            return;
        }
        cancelled = controller.signIn(this);
    }

    private void close() {
        if (cancelled != null) cancelled.set(true);
        countdown.stop();
        finished = true;
        dispose();
    }

    // ---- sign-in events -------------------------------------------------------------------------------------------

    @Override
    public void code(DeviceCode code) {
        if (finished) return;
        this.code = code;
        codeLabel.setText(code.userCode());
        uriLabel.setText(code.verificationUri().replaceFirst("^https://(www\\.)?", ""));
        updateCountdown();
        countdown.start();
        cards.show(body, "code");
    }

    @Override
    public void step(MinecraftLogin.Step step) {
        if (finished) return;
        countdown.stop();
        progressText.setText(I18n.t("signin.step." + step.name().toLowerCase(Locale.ROOT)));
        cards.show(body, "progress");
    }

    @Override
    public void done(AccountManager.SavedAccount account) {
        if (finished) return;
        finished = true;
        countdown.stop();
        dispose();
    }

    @Override
    public void failed(String message, AuthException.Reason reason) {
        if (finished && reason == AuthException.Reason.CANCELLED) return;
        countdown.stop();
        if (reason == AuthException.Reason.CANCELLED) return;
        errorText.setText("<html><div style='width:380px'>" + escape(message) + "</div></html>");
        helpUrl = AuthText.helpUrl(reason);
        help.setVisible(helpUrl != null);
        retry.setVisible(reason != AuthException.Reason.APP_NOT_APPROVED);
        cancel.setText(I18n.t("signin.close"));
        cards.show(body, "error");
    }

    // ---- layout ---------------------------------------------------------------------------------------------------

    private JComponent codePanel() {
        JPanel p = column();
        p.add(stepLabel("1", I18n.t("signin.step1")));
        p.add(Box.createVerticalStrut(8));
        FButton openBrowser = new FButton(I18n.t("signin.open"), FButton.Style.PRIMARY);
        openBrowser.addActionListener(e -> {
            copyCode();
            open(code == null ? null : code.verificationUri());
        });
        p.add(indent(Ui.row(12, openBrowser, uriLabel)));
        p.add(Box.createVerticalStrut(20));
        p.add(stepLabel("2", I18n.t("signin.step2")));
        p.add(Box.createVerticalStrut(8));

        RoundedPanel box = new RoundedPanel(new BorderLayout(), Theme.BLUE_50, Theme.BLUE_300);
        box.setBorder(BorderFactory.createEmptyBorder(12, 18, 12, 18));
        codeLabel.setFont(Theme.mono(30f).deriveFont(java.awt.Font.BOLD));
        codeLabel.setForeground(Theme.BLUE_900);
        box.add(codeLabel, BorderLayout.CENTER);
        box.setPreferredSize(new Dimension(260, 64));
        box.setMaximumSize(new Dimension(260, 64));
        copy.addActionListener(e -> copyCode());
        p.add(indent(Ui.row(12, box, copy)));
        p.add(Box.createVerticalStrut(18));
        p.add(indent(Ui.row(10, waitingText)));
        return p;
    }

    private JComponent errorPanel() {
        JPanel p = column();
        JLabel title = Ui.label(I18n.t("signin.failed"), Theme.bold(17f), Theme.DANGER);
        p.add(title);
        p.add(Box.createVerticalStrut(10));
        errorText.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(errorText);
        return p;
    }

    private JComponent spinner(String text) {
        JPanel p = column();
        JProgressBar bar = new JProgressBar();
        bar.setIndeterminate(true);
        bar.setPreferredSize(new Dimension(240, 6));
        bar.setMaximumSize(new Dimension(240, 6));
        bar.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel label = text != null ? Ui.label(text, Theme.semiBold(16f), Theme.INK) : progressText;
        label.setAlignmentX(Component.CENTER_ALIGNMENT);
        p.add(label);
        p.add(Box.createVerticalStrut(16));
        p.add(bar);
        return p;
    }

    private static JComponent center(JComponent c) {
        JPanel p = Ui.transparent(new java.awt.GridBagLayout());
        p.add(c);
        return p;
    }

    private static JPanel column() {
        JPanel p = Ui.transparent(null);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        return p;
    }

    private static JComponent stepLabel(String number, String text) {
        JLabel badge = new JLabel(number, JLabel.CENTER) {
            @Override
            protected void paintComponent(java.awt.Graphics g0) {
                java.awt.Graphics2D g = (java.awt.Graphics2D) g0.create();
                Theme.antialias(g);
                g.setColor(Theme.GOLD_500);
                g.fillOval(0, 0, getWidth(), getHeight());
                g.dispose();
                super.paintComponent(g0);
            }
        };
        badge.setFont(Theme.bold(13f));
        badge.setForeground(Theme.INK);
        Dimension size = new Dimension(24, 24);
        badge.setPreferredSize(size);
        badge.setMinimumSize(size);
        badge.setMaximumSize(size);
        JComponent row = Ui.row(10, badge, Ui.label(text, Theme.semiBold(15f), Theme.INK));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        return row;
    }

    private static JComponent indent(JComponent c) {
        JPanel p = Ui.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
        p.setBorder(BorderFactory.createEmptyBorder(0, 34, 0, 0));
        p.add(c);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        return p;
    }

    // ---- helpers --------------------------------------------------------------------------------------------------

    private void updateCountdown() {
        if (code == null) return;
        long left = Math.max(0, (code.expiresAtMillis() - System.currentTimeMillis()) / 1000);
        waitingText.setText(I18n.t("signin.waiting", String.format("%d:%02d", left / 60, left % 60)));
    }

    private void copyCode() {
        if (code == null) return;
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(code.userCode()), null);
        copy.setText(I18n.t("signin.copied"));
        Timer reset = new Timer(2000, e -> copy.setText(I18n.t("signin.copy")));
        reset.setRepeats(false);
        reset.start();
    }

    /** Opens only Microsoft, Xbox and Minecraft pages, never an address taken from elsewhere. */
    private void open(String url) {
        if (url == null) return;
        try {
            URI uri = URI.create(url);
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            boolean trusted = "https".equals(uri.getScheme()) && (host.equals("microsoft.com") || host.endsWith(".microsoft.com")
                    || host.endsWith(".live.com") || host.equals("xbox.com") || host.endsWith(".xbox.com")
                    || host.endsWith(".minecraft.net"));
            if (!trusted) return;
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(uri);
            }
        } catch (Exception ignored) {
            // No browser: the address is on screen to type by hand.
        }
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
    }
}

package dev.ff777.launcher.app;

import dev.ff777.launcher.BuildInfo;
import dev.ff777.launcher.app.pages.StatsPage;
import dev.ff777.launcher.app.pages.HomePage;
import dev.ff777.launcher.app.pages.ContentPage;
import dev.ff777.launcher.app.pages.InstancesPage;
import dev.ff777.launcher.app.pages.LogsPage;
import dev.ff777.launcher.app.pages.ScreenshotsPage;
import dev.ff777.launcher.app.pages.ServersPage;
import dev.ff777.launcher.update.Updater;
import dev.ff777.launcher.app.pages.SettingsPage;
import dev.ff777.launcher.app.ui.Icons;
import dev.ff777.launcher.app.ui.Logo;
import dev.ff777.launcher.app.ui.NavButton;
import dev.ff777.launcher.app.ui.RoundedPanel;
import dev.ff777.launcher.app.ui.Theme;
import dev.ff777.launcher.app.ui.Ui;
import dev.ff777.launcher.auth.AccountManager;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.LinkedHashMap;
import java.util.Map;

/** Sidebar on the left, pages in the middle, status bar at the bottom. */
public final class MainWindow extends JFrame implements Navigator, AppController.Listener {
    private final AppController controller;
    private final CardLayout cards = new CardLayout();
    private final JPanel pages = new JPanel(cards);
    private final Map<String, NavButton> nav = new LinkedHashMap<>();
    private final JLabel status = Ui.label("", Theme.regular(13f), Theme.INK_MUTED);
    private final JProgressBar progress = new JProgressBar(0, 1000);
    private final JLabel accountName = Ui.label("", Theme.semiBold(14f), Theme.INK);
    private final JLabel accountState = Ui.label("", Theme.regular(12f), Theme.INK_MUTED);
    private Timer noticeTimer;
    private ContentPage contentPage;
    private ScreenshotsPage screenshotsPage;
    private StatsPage statsPage;
    private boolean updateShown;

    public MainWindow(AppController controller) {
        super("FF777 Launcher");
        this.controller = controller;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setIconImages(Logo.windowIcons());
        setMinimumSize(new Dimension(960, 620));
        setSize(1120, 700);
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.WHITE);
        root.add(sidebar(), BorderLayout.WEST);

        pages.setOpaque(false);
        pages.add(new HomePage(controller, this), HOME);
        pages.add(new InstancesPage(controller, this), INSTANCES);
        pages.add(new ServersPage(controller), SERVERS);
        contentPage = new ContentPage(controller, this);
        pages.add(contentPage, CONTENT);
        screenshotsPage = new ScreenshotsPage(controller);
        pages.add(screenshotsPage, SCREENSHOTS);
        pages.add(new LogsPage(controller), LOGS);
        statsPage = new StatsPage(controller);
        pages.add(statsPage, STATS);
        pages.add(new SettingsPage(controller, this), SETTINGS);
        JPanel center = new JPanel(new BorderLayout());
        center.setBackground(Theme.WHITE);
        center.add(pages, BorderLayout.CENTER);
        center.add(statusBar(), BorderLayout.SOUTH);
        root.add(center, BorderLayout.CENTER);
        setContentPane(root);

        controller.addListener(this);
        show(HOME);
        refreshAccount();
        idleStatus();
        if (controller.settings.checkUpdates) {
            // A moment after the window opens, so the check never slows the start.
            Timer check = new Timer(4000, e -> controller.checkForUpdate(false));
            check.setRepeats(false);
            check.start();
        }
    }

    private JComponent sidebar() {
        JPanel side = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(Theme.WHITE_1);
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(Theme.LINE);
                g.fillRect(getWidth() - 1, 0, 1, getHeight());
            }
        };
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBorder(BorderFactory.createEmptyBorder(22, 16, 16, 17));
        side.setPreferredSize(new Dimension(244, 100));

        Logo logo = new Logo();
        logo.setAlignmentX(Component.LEFT_ALIGNMENT);
        side.add(logo);
        side.add(Box.createVerticalStrut(30));
        JLabel menu = Ui.label(I18n.t("nav.menu"), Theme.semiBold(11f), Theme.INK_MUTED);
        menu.setBorder(BorderFactory.createEmptyBorder(0, 6, 8, 0));
        menu.setAlignmentX(Component.LEFT_ALIGNMENT);
        side.add(menu);
        addNav(side, HOME, Icons.Kind.HOME, I18n.t("nav.home"));
        addNav(side, INSTANCES, Icons.Kind.INSTANCES, I18n.t("nav.instances"));
        addNav(side, SERVERS, Icons.Kind.SERVER, I18n.t("nav.servers"));
        addNav(side, CONTENT, Icons.Kind.CONTENT, I18n.t("nav.content"));
        addNav(side, SCREENSHOTS, Icons.Kind.IMAGE, I18n.t("nav.screenshots"));
        addNav(side, STATS, Icons.Kind.CHART, I18n.t("nav.stats"));
        addNav(side, LOGS, Icons.Kind.LOGS, I18n.t("nav.logs"));
        addNav(side, SETTINGS, Icons.Kind.SETTINGS, I18n.t("nav.settings"));
        side.add(Box.createVerticalGlue());

        RoundedPanel account = new RoundedPanel(new BorderLayout(12, 0), Theme.WHITE, Theme.LINE);
        account.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        account.setAlignmentX(Component.LEFT_ALIGNMENT);
        account.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));
        account.add(new Avatar(), BorderLayout.WEST);
        JPanel texts = Ui.transparent(null);
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        texts.add(accountName);
        texts.add(Box.createVerticalStrut(2));
        texts.add(accountState);
        account.add(texts, BorderLayout.CENTER);
        JLabel chevron = new JLabel(Icons.of(Icons.Kind.MORE, 16, Theme.INK_MUTED));
        account.add(chevron, BorderLayout.EAST);
        account.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        account.setToolTipText(I18n.t("account.menu"));
        account.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                accountMenu().show(account, 0, -accountMenu.getPreferredSize().height - 6);
            }
        });
        side.add(account);
        return side;
    }

    private void addNav(JPanel side, String page, Icons.Kind icon, String label) {
        NavButton button = new NavButton(icon, label, () -> show(page));
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        nav.put(page, button);
        side.add(button);
        side.add(Box.createVerticalStrut(4));
    }

    private JComponent statusBar() {
        JPanel bar = new JPanel(new BorderLayout(16, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(Theme.WHITE);
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(Theme.LINE);
                g.fillRect(0, 0, getWidth(), 1);
            }
        };
        bar.setBorder(BorderFactory.createEmptyBorder(12, 32, 12, 32));
        bar.add(status, BorderLayout.CENTER);
        JPanel right = Ui.transparent(new BorderLayout(16, 0));
        progress.setPreferredSize(new Dimension(240, 8));
        progress.setVisible(false);
        JPanel progressWrap = Ui.transparent(new java.awt.GridBagLayout());
        progressWrap.add(progress);
        right.add(progressWrap, BorderLayout.CENTER);
        right.add(Ui.label("v" + BuildInfo.VERSION, Theme.regular(12f), Theme.INK_MUTED), BorderLayout.EAST);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    @Override
    public void show(String page) {
        cards.show(pages, page);
        nav.forEach((name, button) -> button.setSelected(name.equals(page)));
        if (page.equals(CONTENT)) contentPage.opened();
        if (page.equals(SCREENSHOTS)) screenshotsPage.opened();
        if (page.equals(STATS)) statsPage.opened();
    }

    @Override
    public void presets(dev.ff777.launcher.instance.Instance instance) {
        PresetDialog.show(this, controller, instance);
    }

    @Override
    public void showContent(dev.ff777.launcher.mods.ContentType type, boolean installed, boolean checkUpdates) {
        cards.show(pages, CONTENT);
        nav.forEach((name, button) -> button.setSelected(name.equals(CONTENT)));
    }

    @Override
    public void crashed(String instance, dev.ff777.launcher.crash.CrashReport report) {
        if (getState() == ICONIFIED) setState(NORMAL);
        CrashDialog.show(this, controller, this, instance, report);
    }

    @Override
    public void newInstance() {
        if (controller.busy()) return;
        new NewInstanceDialog(this, controller).setVisible(true);
    }

    private void refreshAccount() {
        switch (controller.accountKind()) {
            case MICROSOFT -> {
                AccountManager.SavedAccount a = controller.microsoftAccount();
                accountName.setText(a.name());
                accountState.setText(I18n.t("account.microsoft"));
            }
            case OFFLINE -> {
                accountName.setText(controller.settings.offlineName);
                accountState.setText(I18n.t("account.offlineDev"));
            }
            case NONE -> {
                accountName.setText(I18n.t("account.none"));
                accountState.setText(I18n.t("account.signInHint"));
            }
        }
        repaint();
    }

    private JPopupMenu accountMenu;

    /** Accounts to switch between, then sign-in and the account settings. */
    private JPopupMenu accountMenu() {
        accountMenu = new JPopupMenu();
        AccountManager.SavedAccount current = controller.microsoftAccount();
        for (AccountManager.SavedAccount a : controller.microsoftAccounts()) {
            JMenuItem item = new JMenuItem(a.name(), a.equals(current) ? Icons.of(Icons.Kind.CHECK, 14, Theme.BLUE_500) : Icons.empty(14));
            item.addActionListener(e -> controller.useAccount(a.id()));
            accountMenu.add(item);
        }
        if (BuildInfo.devMode()) {
            boolean offline = controller.accountKind() == AppController.AccountKind.OFFLINE;
            JMenuItem item = new JMenuItem(I18n.t("account.offlineItem", controller.settings.offlineName),
                    offline ? Icons.of(Icons.Kind.CHECK, 14, Theme.BLUE_500) : Icons.empty(14));
            item.addActionListener(e -> controller.useOffline());
            accountMenu.add(item);
        }
        if (accountMenu.getComponentCount() > 0) accountMenu.addSeparator();
        JMenuItem add = new JMenuItem(I18n.t("account.add"), Icons.of(Icons.Kind.PLUS, 14, Theme.INK_MUTED));
        add.addActionListener(e -> signIn());
        accountMenu.add(add);
        JMenuItem manage = new JMenuItem(I18n.t("account.manage"), Icons.of(Icons.Kind.SETTINGS, 14, Theme.INK_MUTED));
        manage.addActionListener(e -> show(SETTINGS));
        accountMenu.add(manage);
        return accountMenu;
    }

    @Override
    public void signIn() {
        if (controller.accounts == null) {
            JOptionPane.showMessageDialog(this, I18n.t("auth.unavailable"), I18n.t("error.title"), JOptionPane.ERROR_MESSAGE);
            return;
        }
        new SignInDialog(this, controller).setVisible(true);
    }

    @Override
    public void accountsChanged() {
        refreshAccount();
    }

    @Override
    public void signInRequired(String reason) {
        if (reason != null) {
            JOptionPane.showMessageDialog(this, reason, I18n.t("signin.title"), JOptionPane.INFORMATION_MESSAGE);
        }
        signIn();
    }

    private void idleStatus() {
        if (controller.gameRunning()) {
            status.setForeground(Theme.INK);
            status.setText(I18n.t("status.running", controller.runningInstance()));
        } else {
            status.setForeground(Theme.INK_MUTED);
            status.setText(I18n.t("status.ready"));
        }
        progress.setVisible(false);
    }

    // ---- controller events ----------------------------------------------------------------------------------

    @Override
    public void busyChanged() {
        if (controller.busy()) {
            status.setForeground(Theme.INK);
            status.setText(controller.busyLabel());
            progress.setIndeterminate(true);
            progress.setVisible(true);
        } else {
            idleStatus();
        }
    }

    @Override
    public void progress(String stage, long done, long total) {
        if (!controller.busy()) return;
        status.setForeground(Theme.INK);
        String text = StageText.translate(stage);
        if (total > 0) {
            progress.setIndeterminate(false);
            progress.setValue((int) (done * 1000 / total));
            text += "  " + I18n.t("status.count", done, total);
        } else {
            progress.setIndeterminate(true);
        }
        status.setText(text);
        progress.setVisible(true);
    }

    @Override
    public void gameStateChanged() {
        refreshAccount();
        if (!controller.busy()) idleStatus();
        if (controller.gameRunning() && !controller.settings.keepOpen) setState(ICONIFIED);
    }

    @Override
    public void gameExited(int code, boolean stoppedByUser) {
        if (getState() == ICONIFIED) setState(NORMAL);
        // A crash opens the crash helper once the logs are read (see crashed).
    }

    @Override
    public void notice(String message, boolean warning) {
        status.setForeground(warning ? Theme.WARN_ICON : Theme.SUCCESS);
        status.setText(StageText.translate(message));
        if (noticeTimer != null) noticeTimer.stop();
        noticeTimer = new Timer(7000, e -> {
            if (!controller.busy()) idleStatus();
        });
        noticeTimer.setRepeats(false);
        noticeTimer.start();
    }

    @Override
    public void updateAvailable(Updater.Release release) {
        if (updateShown) return;
        updateShown = true;
        showUpdate(this, controller, release);
    }

    /** Offers a newer launcher: install it (signed builds) or open its release page. */
    public static void showUpdate(java.awt.Component parent, AppController controller, Updater.Release release) {
        boolean install = controller.canInstallUpdates() && release.installable();
        String text = I18n.t(install ? "update.available" : "update.availableManual", release.version(), BuildInfo.VERSION);
        Object[] options = install
                ? new Object[]{I18n.t("update.install"), I18n.t("update.page"), I18n.t("update.later")}
                : new Object[]{I18n.t("update.page"), I18n.t("update.later")};
        int choice = JOptionPane.showOptionDialog(parent, text, I18n.t("update.title"), JOptionPane.DEFAULT_OPTION,
                JOptionPane.INFORMATION_MESSAGE, null, options, options[0]);
        if (install && choice == 0) {
            controller.installUpdate(release, () -> JOptionPane.showMessageDialog(parent,
                    I18n.t("update.ready", release.version()), I18n.t("update.title"), JOptionPane.INFORMATION_MESSAGE));
        } else if (choice == (install ? 1 : 0)) {
            dev.ff777.launcher.app.ui.Links.open(release.pageUrl());
        }
    }

    @Override
    public void failed(String title, Throwable error) {
        String message = error.getMessage() != null ? error.getMessage() : error.getClass().getSimpleName();
        JOptionPane.showMessageDialog(this, title + "\n\n" + message, I18n.t("error.title"), JOptionPane.ERROR_MESSAGE);
    }

    /** Round avatar with the first letter of the account name. */
    private final class Avatar extends JComponent {
        Avatar() {
            setPreferredSize(new Dimension(38, 38));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.antialias(g);
            g.setColor(Theme.BLUE_500);
            g.fillOval(0, 0, 38, 38);
            java.awt.image.BufferedImage face = controller.face(controller.microsoftAccount());
            if (face != null) {
                // Pixel art: scale without smoothing, clipped to a rounded square like the game's own avatars.
                g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                g.setClip(new java.awt.geom.RoundRectangle2D.Float(0, 0, 38, 38, 12, 12));
                g.drawImage(face, 0, 0, 38, 38, null);
                g.dispose();
                return;
            }
            if (controller.accountKind() == AppController.AccountKind.NONE) {
                g.setColor(Theme.BLUE_50);
                g.fillOval(0, 0, 38, 38);
                Icons.of(Icons.Kind.USER, 20, Theme.BLUE_500).paintIcon(this, g, 9, 9);
                g.dispose();
                return;
            }
            String name = accountName.getText();
            String letter = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
            g.setFont(Theme.bold(16f));
            g.setColor(Theme.ON_ACCENT);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(letter, (38 - fm.stringWidth(letter)) / 2, (38 - fm.getHeight()) / 2 + fm.getAscent());
            g.dispose();
        }
    }
}

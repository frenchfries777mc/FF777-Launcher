package dev.ff777.launcher.app.pages;

import dev.ff777.launcher.app.AppController;
import dev.ff777.launcher.app.BundledMods;
import dev.ff777.launcher.app.I18n;
import dev.ff777.launcher.app.Navigator;
import dev.ff777.launcher.app.ui.Chip;
import dev.ff777.launcher.app.ui.FButton;
import dev.ff777.launcher.app.ui.Icons;
import dev.ff777.launcher.app.ui.RoundedPanel;
import dev.ff777.launcher.app.ui.Theme;
import dev.ff777.launcher.app.ui.Ui;
import dev.ff777.launcher.instance.Instance;
import dev.ff777.launcher.mods.ContentManager;
import dev.ff777.launcher.mods.ContentType;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;

/** The start page: the selected instance and a big PLAY button. */
public final class HomePage extends JPanel implements AppController.Listener {
    private final AppController controller;
    private final Navigator nav;

    private final JLabel heroCaption = Ui.label("", Theme.semiBold(12f), Theme.BLUE_300);
    private final JLabel heroName = Ui.label("", Theme.bold(32f), Theme.ON_ACCENT);
    private final JLabel heroMeta = Ui.label("", Theme.regular(14f), Theme.alpha(Theme.ON_ACCENT, 210));
    private final JLabel heroPlay = Ui.label("", Theme.regular(13f), Theme.alpha(Theme.GOLD_300, 230));
    private final JPanel chips = Ui.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
    private final FButton play = new FButton("", Icons.of(Icons.Kind.PLAY, 18, Theme.INK), FButton.Style.ACCENT).radius(14);
    private final JComboBox<String> switcher = new JComboBox<>();
    private final JPanel cards = Ui.transparent(new GridLayout(1, 3, 16, 0));
    private final JPanel actions = Ui.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
    private boolean updating;

    public HomePage(AppController controller, Navigator nav) {
        super(new BorderLayout());
        this.controller = controller;
        this.nav = nav;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(28, 32, 20, 32));

        JPanel column = Ui.transparent(null);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        column.add(hero());
        column.add(Box.createVerticalStrut(28));
        JLabel section = Ui.label(I18n.t("home.thisInstance"), Theme.bold(16f), Theme.INK);
        section.setAlignmentX(Component.LEFT_ALIGNMENT);
        column.add(section);
        column.add(Box.createVerticalStrut(12));
        cards.setAlignmentX(Component.LEFT_ALIGNMENT);
        cards.setMaximumSize(new Dimension(Integer.MAX_VALUE, 176));
        column.add(cards);
        column.add(Box.createVerticalStrut(20));
        actions.setAlignmentX(Component.LEFT_ALIGNMENT);
        column.add(actions);
        add(column, BorderLayout.NORTH);

        play.setFont(Theme.bold(18f));
        play.setIconTextGap(10);
        play.addActionListener(e -> onPlay());
        switcher.addActionListener(e -> {
            if (!updating && switcher.getSelectedItem() != null) controller.select((String) switcher.getSelectedItem());
        });
        controller.addListener(this);
        refresh();
    }

    private JComponent hero() {
        RoundedPanel hero = new RoundedPanel(new BorderLayout(24, 0), null, null) {
            @Override
            protected void paintComponent(Graphics g0) {
                super.paintComponent(g0);
                // Decorative block pattern in the top right corner.
                Graphics2D g = (Graphics2D) g0.create();
                Theme.antialias(g);
                int size = 18;
                int[][] blocks = {{0, 0, 40}, {1, 0, 22}, {3, 0, 30}, {1, 1, 34}, {2, 1, 18}, {0, 2, 16}, {2, 2, 26}, {4, 1, 14}};
                int x0 = getWidth() - 6 * (size + 6);
                for (int[] b : blocks) {
                    g.setColor(Theme.alpha(b[2] > 28 ? Theme.GOLD_300 : Theme.BLUE_300, b[2]));
                    g.fillRoundRect(x0 + b[0] * (size + 6), 22 + b[1] * (size + 6), size, size, 5, 5);
                }
                g.dispose();
            }
        }.gradient(Theme.BLUE_900, Theme.HERO_2).radius(18);
        hero.setBorder(BorderFactory.createEmptyBorder(28, 32, 28, 32));
        hero.setAlignmentX(Component.LEFT_ALIGNMENT);
        hero.setMaximumSize(new Dimension(Integer.MAX_VALUE, 250));
        hero.setPreferredSize(new Dimension(800, 250));

        JPanel left = Ui.transparent(null);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        for (JComponent c : new JComponent[]{heroCaption, heroName, heroMeta, heroPlay, chips}) c.setAlignmentX(Component.LEFT_ALIGNMENT);
        left.add(Box.createVerticalGlue());
        left.add(heroCaption);
        left.add(Box.createVerticalStrut(6));
        left.add(heroName);
        left.add(Box.createVerticalStrut(6));
        left.add(heroMeta);
        left.add(Box.createVerticalStrut(4));
        left.add(heroPlay);
        left.add(Box.createVerticalStrut(14));
        left.add(chips);
        left.add(Box.createVerticalGlue());
        hero.add(left, BorderLayout.CENTER);

        JPanel right = Ui.transparent(null);
        right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));
        play.setAlignmentX(Component.CENTER_ALIGNMENT);
        play.setMaximumSize(new Dimension(220, 58));
        play.setPreferredSize(new Dimension(220, 58));
        switcher.setAlignmentX(Component.CENTER_ALIGNMENT);
        switcher.setMaximumSize(new Dimension(220, 34));
        switcher.setPreferredSize(new Dimension(220, 34));
        switcher.setFont(Theme.regular(13f));
        right.add(Box.createVerticalGlue());
        right.add(play);
        right.add(Box.createVerticalStrut(12));
        right.add(switcher);
        hero.add(right, BorderLayout.EAST);
        return hero;
    }

    private void onPlay() {
        Instance selected = controller.selected();
        if (selected == null) {
            nav.newInstance();
        } else if (controller.gameRunning()) {
            controller.stopGame();
        } else {
            controller.play(selected, null);
        }
    }

    @Override
    public void instancesChanged() {
        refresh();
    }

    @Override
    public void busyChanged() {
        refresh();
    }

    @Override
    public void gameStateChanged() {
        refresh();
    }

    @Override
    public void accountsChanged() {
        refresh();
    }

    private void refresh() {
        Instance selected = controller.selected();
        updating = true;
        DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>();
        for (Instance i : controller.instances()) model.addElement(i.name);
        switcher.setModel(model);
        if (selected != null) switcher.setSelectedItem(selected.name);
        switcher.setVisible(controller.instances().size() > 1);
        updating = false;

        chips.removeAll();
        cards.removeAll();
        actions.removeAll();
        if (selected == null) {
            heroCaption.setText(I18n.t("home.welcome").toUpperCase());
            heroName.setText(I18n.t("home.empty.title"));
            heroMeta.setText(I18n.t("home.empty.text"));
            heroPlay.setText(" ");
            play.setText(I18n.t("home.newInstance"));
            play.setIcon(Icons.of(Icons.Kind.PLUS, 18, Theme.INK));
            play.setStyle(FButton.Style.ACCENT);
            play.setEnabled(!controller.busy());
            cards.add(card(Theme.BLUE_500, I18n.t("card.performance"), "Sodium · Lithium", I18n.t("card.performance.desc"), null));
            cards.add(card(Theme.GOLD_500, I18n.t("card.graphics"), "Iris", I18n.t("card.graphics.desc"), null));
            cards.add(card(Theme.dark() ? Theme.GOLD_300 : Theme.BLUE_900, I18n.t("card.ff777"), I18n.t("card.ff777.hud"), I18n.t("card.ff777.desc"), null));
        } else {
            boolean running = controller.gameRunning();
            boolean thisRunning = selected.name.equals(controller.runningInstance());
            heroCaption.setText(I18n.t("home.selected").toUpperCase());
            heroName.setText(selected.name);
            heroMeta.setText(meta(selected));
            heroPlay.setText(playLine(selected));
            boolean ff777 = BundledMods.supports(selected.gameVersion) && hasFf777(selected);
            if (ff777) chips.add(heroChip("FF777 HUD", Theme.GOLD_300));
            if (selected.hasModFile("sodium")) chips.add(heroChip("Sodium", Theme.SUCCESS));
            if (selected.hasModFile("lithium")) chips.add(heroChip("Lithium", Theme.SUCCESS));
            if (selected.hasModFile("iris")) chips.add(heroChip("Iris", Theme.SUCCESS));
            if (chips.getComponentCount() == 0) chips.add(heroChip(I18n.t("home.vanilla"), Theme.BLUE_300));

            if (thisRunning) {
                play.setText(I18n.t("home.stop"));
                play.setIcon(Icons.of(Icons.Kind.STOP, 18, Theme.INK));
                play.setStyle(FButton.Style.GHOST);
                play.setEnabled(true);
            } else {
                // Without an account the same button starts the sign-in first.
                play.setText(controller.canPlay() ? I18n.t("home.play") : I18n.t("home.signInToPlay"));
                play.setIcon(Icons.of(controller.canPlay() ? Icons.Kind.PLAY : Icons.Kind.USER, 18, Theme.INK));
                play.setStyle(FButton.Style.ACCENT);
                play.setEnabled(!controller.busy() && !running);
            }
            play.setToolTipText(controller.canPlay() ? null : I18n.t("home.signInHint"));

            boolean perf = selected.hasModFile("sodium") || selected.hasModFile("lithium");
            cards.add(card(Theme.BLUE_500, I18n.t("card.performance"),
                    perf ? join(selected, "sodium", "Sodium", "lithium", "Lithium") : I18n.t("card.off"),
                    I18n.t("card.performance.desc"), null));
            FButton shaders = new FButton(I18n.t("card.graphics.find"), Icons.of(Icons.Kind.SEARCH, 16, Theme.BLUE_500), FButton.Style.SUBTLE);
            shaders.setForeground(Theme.BLUE_700);
            shaders.setMargin(new java.awt.Insets(0, 2, 0, 10)); // line the icon up with the card text
            shaders.addActionListener(e -> {
                nav.show(Navigator.CONTENT);
                controller.requestContent(ContentType.SHADER, false, false);
            });
            boolean iris = selected.hasModFile("iris");
            boolean shadersPossible = ContentManager.unsupported(selected, ContentType.SHADER) == null;
            cards.add(card(Theme.GOLD_500, I18n.t("card.graphics"), iris ? I18n.t("card.graphics.on") : I18n.t("card.off"),
                    I18n.t("card.graphics.desc"), shadersPossible ? shaders : null));
            cards.add(card(Theme.dark() ? Theme.GOLD_300 : Theme.BLUE_900, I18n.t("card.ff777"),
                    ff777 ? I18n.t("card.ff777.on") : I18n.t("card.ff777.soon"),
                    ff777 ? I18n.t("card.ff777.desc") : I18n.t("card.ff777.soonDesc"), null));

            FButton folder = new FButton(I18n.t("action.openFolder"), Icons.of(Icons.Kind.FOLDER, 16, Theme.INK_MUTED), FButton.Style.GHOST);
            folder.addActionListener(e -> Ui.openFolder(controller.launcher.instances.gameDir(selected)));
            FButton repair = new FButton(I18n.t("action.repair"), Icons.of(Icons.Kind.REFRESH, 16, Theme.INK_MUTED), FButton.Style.GHOST);
            repair.setEnabled(!controller.busy() && !thisRunning);
            repair.addActionListener(e -> controller.repair(selected));
            FButton logs = new FButton(I18n.t("action.logs"), Icons.of(Icons.Kind.LOGS, 16, Theme.INK_MUTED), FButton.Style.GHOST);
            logs.addActionListener(e -> nav.show(Navigator.LOGS));
            FButton presets = new FButton(I18n.t("action.presets"), Icons.of(Icons.Kind.GAUGE, 16, Theme.INK_MUTED), FButton.Style.GHOST);
            presets.setEnabled(!thisRunning);
            presets.addActionListener(e -> nav.presets(selected));
            if (!controller.settings.servers.isEmpty()) {
                FButton servers = new FButton(I18n.t("home.joinServer"), Icons.of(Icons.Kind.SERVER, 16, Theme.BLUE_500), FButton.Style.GHOST);
                servers.setEnabled(!controller.busy() && !running);
                servers.addActionListener(e -> serverMenu(selected).show(servers, 0, servers.getHeight() + 4));
                actions.add(servers);
                actions.add(Box.createHorizontalStrut(10));
            }
            actions.add(presets);
            actions.add(Box.createHorizontalStrut(10));
            actions.add(folder);
            actions.add(Box.createHorizontalStrut(10));
            actions.add(repair);
            actions.add(Box.createHorizontalStrut(10));
            actions.add(logs);
        }
        revalidate();
        repaint();
    }

    /** Favourite servers, joined with this instance (or the one saved for the server). */
    private javax.swing.JPopupMenu serverMenu(Instance selected) {
        javax.swing.JPopupMenu menu = new javax.swing.JPopupMenu();
        for (dev.ff777.launcher.app.AppSettings.ServerEntry entry : controller.settings.servers) {
            Instance target = selected;
            if (entry.instance != null) {
                target = null;
                for (Instance i : controller.instances()) if (i.name.equals(entry.instance)) target = i;
            }
            Instance chosen = target;
            javax.swing.JMenuItem item = new javax.swing.JMenuItem(entry.name + "  (" + entry.address + ")");
            item.setEnabled(chosen != null);
            item.addActionListener(e -> {
                controller.select(chosen.name);
                controller.play(chosen, entry.address);
            });
            menu.add(item);
        }
        menu.addSeparator();
        javax.swing.JMenuItem manage = new javax.swing.JMenuItem(I18n.t("home.manageServers"));
        manage.addActionListener(e -> nav.show(Navigator.SERVERS));
        menu.add(manage);
        return menu;
    }

    private static boolean hasFf777(Instance instance) {
        return instance.hasModFile("ff777-client");
    }

    private static String join(Instance i, String p1, String n1, String p2, String n2) {
        StringBuilder sb = new StringBuilder();
        if (i.hasModFile(p1)) sb.append(n1);
        if (i.hasModFile(p2)) sb.append(sb.length() > 0 ? " · " : "").append(n2);
        return sb.toString();
    }

    public static String meta(Instance i) {
        StringBuilder sb = new StringBuilder("Minecraft ").append(i.gameVersion);
        if (!"none".equals(i.loader)) {
            sb.append(" · ").append("legacy-fabric".equals(i.loader) ? "Legacy Fabric" : "Fabric");
            if (i.loaderVersion != null) sb.append(' ').append(i.loaderVersion);
        } else {
            sb.append(" · ").append(I18n.t("loader.vanilla"));
        }
        sb.append(" · ").append(I18n.t("home.modCount", i.mods.size()));
        return sb.toString();
    }

    /** "Played 3h 12m · last today", or "Not played yet". */
    public static String playLine(Instance i) {
        if (i.lastPlayed == null) return I18n.t("play.never");
        return I18n.t("play.time", dev.ff777.launcher.app.Fmt.duration(i.playSeconds),
                dev.ff777.launcher.app.Fmt.day(i.lastPlayed, System.currentTimeMillis()));
    }

    private static JComponent heroChip(String text, Color dot) {
        JPanel wrap = Ui.transparent(new BorderLayout());
        wrap.add(new Chip(text, Theme.alpha(Theme.ON_ACCENT, 30), Theme.ON_ACCENT, dot), BorderLayout.CENTER);
        wrap.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8));
        return wrap;
    }

    private static JComponent card(Color accent, String title, String value, String desc, JComponent action) {
        RoundedPanel card = new RoundedPanel(new BorderLayout(), Theme.WHITE_1, Theme.LINE);
        card.setBorder(BorderFactory.createEmptyBorder(16, 18, 14, 18));
        JPanel texts = Ui.transparent(null);
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        JPanel titleRow = Ui.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
        JComponent dot = new JComponent() {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Theme.antialias(g);
                g.setColor(accent);
                g.fillRoundRect(0, 4, 10, 10, 4, 4);
                g.dispose();
            }
        };
        dot.setPreferredSize(new Dimension(18, 18));
        titleRow.add(dot);
        titleRow.add(Ui.label(title, Theme.semiBold(13f), Theme.INK_MUTED));
        titleRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        texts.add(titleRow);
        texts.add(Box.createVerticalStrut(8));
        JLabel v = Ui.label(value, Theme.bold(17f), Theme.INK);
        v.setAlignmentX(Component.LEFT_ALIGNMENT);
        texts.add(v);
        texts.add(Box.createVerticalStrut(6));
        // HTML widths render a little wider than the number given; 170 keeps two lines inside the narrowest card.
        JLabel d = Ui.wrapped(desc, Theme.regular(13f), Theme.INK_MUTED, 170);
        d.setAlignmentX(Component.LEFT_ALIGNMENT);
        texts.add(d);
        if (action != null) {
            texts.add(Box.createVerticalStrut(6));
            JPanel a = Ui.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
            a.add(action);
            a.setAlignmentX(Component.LEFT_ALIGNMENT);
            texts.add(a);
        }
        card.add(texts, BorderLayout.NORTH);
        return card;
    }
}

package dev.ff777.launcher.app.pages;

import dev.ff777.launcher.app.AppController;
import dev.ff777.launcher.app.I18n;
import dev.ff777.launcher.app.Navigator;
import dev.ff777.launcher.app.ui.Chip;
import dev.ff777.launcher.app.ui.FButton;
import dev.ff777.launcher.app.ui.Icons;
import dev.ff777.launcher.app.ui.RoundedPanel;
import dev.ff777.launcher.app.ui.Theme;
import dev.ff777.launcher.app.ui.Ui;
import dev.ff777.launcher.instance.Instance;
import dev.ff777.launcher.mods.ContentType;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/** All instances as cards, with play, repair, open folder and delete. */
public final class InstancesPage extends JPanel implements AppController.Listener {
    private final AppController controller;
    private final Navigator nav;
    private final JPanel list = Ui.transparent(null);

    public InstancesPage(AppController controller, Navigator nav) {
        super(new BorderLayout());
        this.controller = controller;
        this.nav = nav;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(28, 32, 20, 32));

        FButton create = new FButton(I18n.t("instances.new"), Icons.of(Icons.Kind.PLUS, 16, Theme.ON_ACCENT), FButton.Style.PRIMARY);
        create.addActionListener(e -> nav.newInstance());
        FButton importPack = new FButton(I18n.t("instances.import"), Icons.of(Icons.Kind.DOWNLOAD, 16, Theme.INK_MUTED), FButton.Style.GHOST);
        importPack.addActionListener(e -> PackDialogs.importPack(this, controller));
        add(Ui.header(I18n.t("instances.title"), I18n.t("instances.subtitle"), Ui.row(10, importPack, create)), BorderLayout.NORTH);

        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        JPanel holder = Ui.transparent(new BorderLayout());
        holder.add(list, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(holder);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(scroll, BorderLayout.CENTER);

        controller.addListener(this);
        refresh();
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

    private void refresh() {
        list.removeAll();
        if (controller.instances().isEmpty()) {
            JLabel empty = Ui.label(I18n.t("instances.empty"), Theme.regular(14f), Theme.INK_MUTED);
            empty.setBorder(BorderFactory.createEmptyBorder(24, 4, 0, 0));
            list.add(empty);
        }
        Instance selected = controller.selected();
        for (Instance instance : controller.instances()) {
            JComponent row = row(instance, selected != null && selected.name.equals(instance.name));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            list.add(row);
            list.add(Box.createVerticalStrut(10));
        }
        list.revalidate();
        list.repaint();
    }

    private JComponent row(Instance instance, boolean selected) {
        boolean running = instance.name.equals(controller.runningInstance());
        RoundedPanel row = new RoundedPanel(new BorderLayout(16, 0), selected ? Theme.BLUE_50 : Theme.WHITE,
                selected ? Theme.BLUE_300 : Theme.LINE);
        row.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 80));
        row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        row.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                controller.select(instance.name);
            }
        });

        row.add(new VersionBadge(instance.gameVersion), BorderLayout.WEST);

        JPanel texts = Ui.transparent(null);
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        JPanel titleRow = Ui.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
        titleRow.add(Ui.label(instance.name, Theme.semiBold(16f), Theme.INK));
        if (selected) {
            titleRow.add(Box.createHorizontalStrut(10));
            titleRow.add(new Chip(I18n.t("instances.selected"), Theme.BLUE_500, Theme.ON_ACCENT));
        }
        if (running) {
            titleRow.add(Box.createHorizontalStrut(8));
            titleRow.add(new Chip(I18n.t("instances.running"), Theme.GOLD_300, Theme.INK, Theme.SUCCESS));
        }
        titleRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        texts.add(Box.createVerticalGlue());
        texts.add(titleRow);
        texts.add(Box.createVerticalStrut(4));
        JLabel meta = Ui.label(HomePage.meta(instance) + "  ·  " + HomePage.playLine(instance), Theme.regular(13f), Theme.INK_MUTED);
        meta.setAlignmentX(Component.LEFT_ALIGNMENT);
        texts.add(meta);
        texts.add(Box.createVerticalGlue());
        row.add(texts, BorderLayout.CENTER);

        FButton play = new FButton(I18n.t("home.play"), Icons.of(Icons.Kind.PLAY, 14, Theme.ON_ACCENT), FButton.Style.PRIMARY);
        play.setEnabled(!controller.busy() && !controller.gameRunning());
        play.addActionListener(e -> {
            controller.select(instance.name);
            controller.play(instance, null);
        });
        FButton more = new FButton("", Icons.of(Icons.Kind.MORE, 18, Theme.INK_MUTED), FButton.Style.SUBTLE);
        more.setPreferredSize(new Dimension(40, 38));
        more.getAccessibleContext().setAccessibleName(I18n.t("instances.more"));
        more.setToolTipText(I18n.t("instances.more"));
        more.addActionListener(e -> menu(instance, running).show(more, 0, more.getHeight() + 4));
        JPanel buttons = Ui.transparent(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        buttons.add(play);
        buttons.add(more);
        row.add(buttons, BorderLayout.EAST);
        return row;
    }

    private JPopupMenu menu(Instance instance, boolean running) {
        JPopupMenu menu = new JPopupMenu();
        JMenuItem select = new JMenuItem(I18n.t("instances.select"));
        select.addActionListener(e -> {
            controller.select(instance.name);
            nav.show(Navigator.HOME);
        });
        JMenuItem content = new JMenuItem(I18n.t("instances.content"));
        content.addActionListener(e -> {
            controller.select(instance.name);
            nav.show(Navigator.CONTENT);
            controller.requestContent(ContentType.MOD, true, false);
        });
        JMenuItem presets = new JMenuItem(I18n.t("action.presets"));
        presets.setEnabled(!running);
        presets.addActionListener(e -> nav.presets(instance));
        JMenuItem folder = new JMenuItem(I18n.t("action.openFolder"));
        folder.addActionListener(e -> Ui.openFolder(controller.launcher.instances.gameDir(instance)));
        JMenuItem export = new JMenuItem(I18n.t("instances.export"));
        export.setEnabled(!controller.busy());
        export.addActionListener(e -> PackDialogs.exportPack(this, controller, instance));
        JMenuItem backups = new JMenuItem(I18n.t("instances.backups"));
        backups.addActionListener(e -> BackupsDialog.show(this, controller, instance));
        JMenuItem clone = new JMenuItem(I18n.t("instances.clone"));
        clone.setEnabled(!controller.busy() && !running);
        clone.addActionListener(e -> InstanceCopyDialogs.cloneInstance(this, controller, instance));
        JMenuItem takeSettings = new JMenuItem(I18n.t("instances.copySettings"));
        takeSettings.setEnabled(!running);
        takeSettings.addActionListener(e -> InstanceCopyDialogs.copySettings(this, controller, instance));
        JMenuItem repair = new JMenuItem(I18n.t("action.repair"));
        repair.setEnabled(!controller.busy() && !running);
        repair.addActionListener(e -> controller.repair(instance));
        JMenuItem delete = new JMenuItem(I18n.t("instances.delete"));
        delete.setForeground(Theme.DANGER);
        delete.setEnabled(!controller.busy() && !running);
        delete.addActionListener(e -> {
            int answer = JOptionPane.showConfirmDialog(this, I18n.t("instances.delete.confirm", instance.name),
                    I18n.t("instances.delete"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
            if (answer == JOptionPane.OK_OPTION) controller.delete(instance);
        });
        menu.add(select);
        menu.add(content);
        menu.add(presets);
        menu.addSeparator();
        menu.add(folder);
        menu.add(backups);
        menu.add(export);
        menu.add(clone);
        menu.add(takeSettings);
        menu.add(repair);
        menu.addSeparator();
        menu.add(delete);
        return menu;
    }

    /** Navy square with the Minecraft version, like a game icon. */
    static final class VersionBadge extends JComponent {
        private final String version;

        VersionBadge(String version) {
            this.version = version;
            setPreferredSize(new Dimension(52, 52));
            setFont(Theme.bold(version.length() > 5 ? 11f : 14f));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.antialias(g);
            int s = Math.min(getWidth(), getHeight());
            int y0 = (getHeight() - s) / 2;
            g.setColor(Theme.BLUE_900);
            g.fillRoundRect(0, y0, s, s, 14, 14);
            g.setColor(Theme.GOLD_500);
            g.fillRoundRect(8, y0 + s - 8, s - 16, 3, 3, 3);
            g.setFont(getFont());
            FontMetrics fm = g.getFontMetrics();
            String text = version;
            while (fm.stringWidth(text) > s - 8 && text.length() > 2) text = text.substring(0, text.length() - 1);
            g.setColor(Theme.ON_ACCENT);
            g.drawString(text, (s - fm.stringWidth(text)) / 2, y0 + (s - fm.getHeight()) / 2 + fm.getAscent() - 2);
            g.dispose();
        }
    }
}

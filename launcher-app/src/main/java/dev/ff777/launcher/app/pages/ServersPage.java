package dev.ff777.launcher.app.pages;

import dev.ff777.launcher.app.AppController;
import dev.ff777.launcher.app.AppSettings;
import dev.ff777.launcher.app.I18n;
import dev.ff777.launcher.app.ui.FButton;
import dev.ff777.launcher.app.ui.Icons;
import dev.ff777.launcher.app.ui.RoundedPanel;
import dev.ff777.launcher.app.ui.Theme;
import dev.ff777.launcher.app.ui.Ui;
import dev.ff777.launcher.instance.Instance;
import dev.ff777.launcher.launch.ServerAddress;
import dev.ff777.launcher.net.ServerPing;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.HierarchyEvent;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Favourite servers: join one with a single click, with the selected instance or one chosen for it. */
public final class ServersPage extends JPanel implements AppController.Listener {
    private final AppController controller;
    private final JPanel list = Ui.transparent(null);
    /** Status checks, a few at a time, on daemon threads so they never keep the launcher alive. */
    private static final ExecutorService PINGS = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "ff777-server-status");
        t.setDaemon(true);
        return t;
    });
    /** Statuses older than this are checked again when the page is shown. */
    private static final long STALE_MILLIS = 60_000;
    private final ServerPing pinger = new ServerPing();
    /** Last answer per address; a missing entry means "not checked yet". */
    private final Map<String, Checked> statuses = new ConcurrentHashMap<>();

    /** One status check: {@code status} null while checking or when the server did not answer. */
    private record Checked(ServerPing.Status status, boolean done, long at) {
    }

    public ServersPage(AppController controller) {
        super(new BorderLayout());
        this.controller = controller;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(28, 32, 20, 32));

        FButton add = new FButton(I18n.t("servers.add"), Icons.of(Icons.Kind.PLUS, 16, Theme.ON_ACCENT), FButton.Style.PRIMARY);
        add.addActionListener(e -> edit(null));
        FButton check = new FButton(I18n.t("servers.status.refresh"), Icons.of(Icons.Kind.REFRESH, 16, Theme.INK), FButton.Style.GHOST);
        check.addActionListener(e -> checkAll(true));
        add(Ui.header(I18n.t("servers.title"), I18n.t("servers.subtitle"), Ui.row(8, check, add)), BorderLayout.NORTH);
        // Check the servers when the page is opened, like the game's server list does; nothing is sent before.
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) checkAll(false);
        });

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

    /** Asks every saved server for its status; {@code force} also checks fresh ones. */
    private void checkAll(boolean force) {
        long now = System.currentTimeMillis();
        for (AppSettings.ServerEntry entry : controller.settings.servers) {
            String address = entry.address;
            Checked last = statuses.get(address);
            if (last != null && (!last.done() || (!force && now - last.at() < STALE_MILLIS))) continue;
            statuses.put(address, new Checked(last == null ? null : last.status(), false, now));
            PINGS.execute(() -> {
                ServerPing.Status status;
                try {
                    status = pinger.ping(address);
                } catch (Exception e) {
                    status = null;
                }
                statuses.put(address, new Checked(status, true, System.currentTimeMillis()));
                SwingUtilities.invokeLater(this::refresh);
            });
        }
        refresh();
    }

    /** The status line under a server's address. */
    private JLabel statusLabel(String address) {
        Checked c = statuses.get(address);
        JLabel label;
        if (c == null || (!c.done() && c.status() == null)) {
            label = Ui.label(I18n.t("servers.status.checking"), Theme.regular(13f), Theme.INK_MUTED);
        } else if (c.status() == null) {
            label = Ui.label("\u25CF " + I18n.t("servers.status.offline"), Theme.regular(13f), Theme.DANGER);
        } else {
            ServerPing.Status s = c.status();
            StringBuilder text = new StringBuilder("\u25CF ").append(I18n.t("servers.status.players", s.online(), s.max()));
            if (s.pingMillis() >= 0) text.append("  \u00B7  ").append(I18n.t("servers.status.ping", s.pingMillis()));
            String firstLine = s.motd() == null ? "" : s.motd().lines().findFirst().orElse("").strip();
            if (firstLine.length() > 60) firstLine = firstLine.substring(0, 60) + "\u2026";
            if (!firstLine.isEmpty()) text.append("  \u00B7  ").append(firstLine);
            label = Ui.label(text.toString(), Theme.regular(13f), Theme.SUCCESS_TEXT);
            StringBuilder tip = new StringBuilder("<html>");
            if (s.version() != null && !s.version().isBlank()) tip.append(escape(I18n.t("servers.status.version", s.version()))).append("<br>");
            if (s.motd() != null && !s.motd().isBlank()) tip.append(escape(s.motd()).replace("\n", "<br>")).append("<br>");
            if (!s.samplePlayers().isEmpty()) tip.append(escape(String.join(", ", s.samplePlayers())));
            label.setToolTipText(tip.length() > 6 ? tip.append("</html>").toString() : null);
        }
        return label;
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void refresh() {
        list.removeAll();
        if (controller.settings.servers.isEmpty()) {
            JLabel empty = Ui.wrapped(I18n.t("servers.empty"), Theme.regular(14f), Theme.INK_MUTED, 560);
            empty.setBorder(BorderFactory.createEmptyBorder(24, 4, 0, 0));
            empty.setAlignmentX(Component.LEFT_ALIGNMENT);
            list.add(empty);
        }
        for (AppSettings.ServerEntry entry : controller.settings.servers) {
            JComponent row = row(entry);
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            list.add(row);
            list.add(Box.createVerticalStrut(10));
        }
        list.revalidate();
        list.repaint();
    }

    /** The instance this server starts with: its own, or the selected one. Null if that instance is gone. */
    private Instance instanceFor(AppSettings.ServerEntry entry) {
        if (entry.instance == null) return controller.selected();
        for (Instance i : controller.instances()) {
            if (i.name.equals(entry.instance)) return i;
        }
        return null;
    }

    private JComponent row(AppSettings.ServerEntry entry) {
        RoundedPanel row = new RoundedPanel(new BorderLayout(16, 0), Theme.WHITE, Theme.LINE);
        row.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 100));

        RoundedPanel badge = new RoundedPanel(new BorderLayout(), Theme.BLUE_900, null).radius(14);
        badge.setPreferredSize(new Dimension(52, 52));
        badge.add(new JLabel(Icons.of(Icons.Kind.SERVER, 24, Theme.GOLD_300), JLabel.CENTER), BorderLayout.CENTER);
        row.add(badge, BorderLayout.WEST);

        Instance instance = instanceFor(entry);
        JPanel texts = Ui.transparent(null);
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        JLabel name = Ui.label(entry.name, Theme.semiBold(16f), Theme.INK);
        String with = entry.instance == null
                ? I18n.t("servers.withSelected", instance == null ? "-" : instance.name)
                : instance == null ? I18n.t("servers.instanceGone", entry.instance) : I18n.t("servers.with", instance.name);
        JLabel meta = Ui.label(entry.address + "  ·  " + with, Theme.regular(13f), instance == null ? Theme.DANGER : Theme.INK_MUTED);
        name.setAlignmentX(Component.LEFT_ALIGNMENT);
        meta.setAlignmentX(Component.LEFT_ALIGNMENT);
        texts.add(Box.createVerticalGlue());
        texts.add(name);
        texts.add(Box.createVerticalStrut(4));
        texts.add(meta);
        JLabel status = statusLabel(entry.address);
        status.setAlignmentX(Component.LEFT_ALIGNMENT);
        texts.add(Box.createVerticalStrut(4));
        texts.add(status);
        texts.add(Box.createVerticalGlue());
        row.add(texts, BorderLayout.CENTER);

        FButton join = new FButton(I18n.t("servers.join"), Icons.of(Icons.Kind.PLAY, 14, Theme.ON_ACCENT), FButton.Style.PRIMARY);
        join.setEnabled(instance != null && !controller.busy() && !controller.gameRunning());
        join.setToolTipText(controller.canPlay() ? null : I18n.t("home.signInHint"));
        join.addActionListener(e -> {
            controller.select(instance.name);
            controller.play(instance, entry.address);
        });
        FButton more = new FButton("", Icons.of(Icons.Kind.MORE, 18, Theme.INK_MUTED), FButton.Style.SUBTLE);
        more.setPreferredSize(new Dimension(40, 38));
        more.getAccessibleContext().setAccessibleName(I18n.t("instances.more"));
        more.setToolTipText(I18n.t("instances.more"));
        more.addActionListener(e -> menu(entry).show(more, 0, more.getHeight() + 4));
        JPanel buttons = Ui.transparent(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        buttons.add(join);
        buttons.add(more);
        row.add(buttons, BorderLayout.EAST);
        return row;
    }

    private JPopupMenu menu(AppSettings.ServerEntry entry) {
        JPopupMenu menu = new JPopupMenu();
        JMenuItem edit = new JMenuItem(I18n.t("servers.edit"));
        edit.addActionListener(e -> edit(entry));
        JMenuItem copy = new JMenuItem(I18n.t("servers.copy"));
        copy.addActionListener(e -> {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(entry.address), null);
            controller.notice(I18n.t("servers.copied", entry.address));
        });
        JMenuItem up = new JMenuItem(I18n.t("servers.up"));
        int index = controller.settings.servers.indexOf(entry);
        up.setEnabled(index > 0);
        up.addActionListener(e -> {
            controller.settings.servers.remove(entry);
            controller.settings.servers.add(index - 1, entry);
            saveAndRefresh();
        });
        JMenuItem delete = new JMenuItem(I18n.t("servers.delete"));
        delete.setForeground(Theme.DANGER);
        delete.addActionListener(e -> {
            int answer = JOptionPane.showConfirmDialog(this, I18n.t("servers.delete.confirm", entry.name),
                    I18n.t("servers.delete"), JOptionPane.OK_CANCEL_OPTION);
            if (answer == JOptionPane.OK_OPTION) {
                controller.settings.servers.remove(entry);
                saveAndRefresh();
            }
        });
        menu.add(edit);
        menu.add(copy);
        menu.add(up);
        menu.addSeparator();
        menu.add(delete);
        return menu;
    }

    private void saveAndRefresh() {
        controller.serversChanged(); // also refreshes this page (instancesChanged)
    }

    /** Adds a server ({@code existing} null) or changes one. Asks again until the address is usable or cancelled. */
    private void edit(AppSettings.ServerEntry existing) {
        JTextField name = new JTextField(existing == null ? "" : existing.name, 24);
        JTextField address = new JTextField(existing == null ? "" : existing.address, 24);
        JComboBox<String> instance = new JComboBox<>();
        instance.addItem(I18n.t("servers.useSelected"));
        for (Instance i : controller.instances()) instance.addItem(i.name);
        if (existing != null && existing.instance != null) instance.setSelectedItem(existing.instance);
        JLabel hint = Ui.wrapped(I18n.t("servers.addressHint"), Theme.regular(12f), Theme.INK_MUTED, 300);

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 0, 4, 10);
        c.anchor = GridBagConstraints.WEST;
        String[] labels = {I18n.t("servers.name"), I18n.t("servers.address"), I18n.t("servers.instance")};
        JComponent[] fields = {name, address, instance};
        for (int r = 0; r < labels.length; r++) {
            c.gridx = 0;
            c.gridy = r;
            c.fill = GridBagConstraints.NONE;
            form.add(new JLabel(labels[r]), c);
            c.gridx = 1;
            c.fill = GridBagConstraints.HORIZONTAL;
            form.add(fields[r], c);
        }
        c.gridx = 1;
        c.gridy = labels.length;
        form.add(hint, c);

        String title = I18n.t(existing == null ? "servers.add" : "servers.edit");
        while (true) {
            int answer = JOptionPane.showConfirmDialog(this, form, title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (answer != JOptionPane.OK_OPTION) return;
            String normalized = ServerAddress.normalize(address.getText());
            if (normalized == null) {
                JOptionPane.showMessageDialog(this, I18n.t("servers.badAddress"), title, JOptionPane.WARNING_MESSAGE);
                continue;
            }
            String label = name.getText().strip();
            if (label.isEmpty()) label = normalized;
            if (label.length() > 48) label = label.substring(0, 48);
            String chosen = instance.getSelectedIndex() <= 0 ? null : (String) instance.getSelectedItem();
            if (existing == null) {
                controller.settings.servers.add(new AppSettings.ServerEntry(label, normalized, chosen));
            } else {
                existing.name = label;
                existing.address = normalized;
                existing.instance = chosen;
            }
            saveAndRefresh();
            checkAll(false);
            return;
        }
    }
}

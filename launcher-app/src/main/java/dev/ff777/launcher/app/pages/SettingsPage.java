package dev.ff777.launcher.app.pages;

import dev.ff777.launcher.BuildInfo;
import dev.ff777.launcher.app.AppController;
import dev.ff777.launcher.app.I18n;
import dev.ff777.launcher.app.Navigator;
import dev.ff777.launcher.app.ui.Chip;
import dev.ff777.launcher.auth.AccountManager;
import dev.ff777.launcher.app.ui.FButton;
import dev.ff777.launcher.app.ui.Icons;
import dev.ff777.launcher.app.ui.RoundedPanel;
import dev.ff777.launcher.app.ui.Theme;
import dev.ff777.launcher.app.ui.Ui;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.List;

/** Language, memory, account (development), data folder and about. Changes are saved immediately. */
public final class SettingsPage extends JPanel implements AppController.Listener {
    private final AppController controller;
    private final Navigator navigator;
    private final JPanel accountList = Ui.transparent(null);

    public SettingsPage(AppController controller, Navigator navigator) {
        super(new BorderLayout());
        this.controller = controller;
        this.navigator = navigator;
        controller.addListener(this);
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(28, 32, 20, 32));
        add(Ui.header(I18n.t("settings.title"), I18n.t("settings.subtitle"), null), BorderLayout.NORTH);

        JPanel column = Ui.transparent(null);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        column.add(section(I18n.t("settings.general"), general()));
        column.add(Box.createVerticalStrut(14));
        column.add(section(I18n.t("settings.memory"), memory()));
        column.add(Box.createVerticalStrut(14));
        column.add(section(I18n.t("settings.account"), account()));
        column.add(Box.createVerticalStrut(14));
        column.add(section(I18n.t("settings.backups"), backups()));
        column.add(Box.createVerticalStrut(14));
        column.add(section(I18n.t("settings.updates"), updates()));
        column.add(Box.createVerticalStrut(14));
        column.add(section(I18n.t("settings.data"), data()));
        column.add(Box.createVerticalStrut(14));
        column.add(section(I18n.t("settings.about"), about()));

        JPanel holder = Ui.transparent(new BorderLayout());
        holder.add(column, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(holder);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(scroll, BorderLayout.CENTER);
    }

    private JComponent section(String title, JComponent body) {
        // The height follows the content, so a section can grow (for example when an account is added).
        RoundedPanel card = new RoundedPanel(new BorderLayout(0, 12), Theme.WHITE, Theme.LINE) {
            @Override
            public Dimension getMaximumSize() {
                return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
            }
        };
        card.setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));
        card.add(Ui.label(title, Theme.bold(15f), Theme.INK), BorderLayout.NORTH);
        card.add(body, BorderLayout.CENTER);
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        return card;
    }

    private static JPanel stack() {
        JPanel p = Ui.transparent(null);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        return p;
    }

    private static JComponent left(JComponent c) {
        JPanel p = Ui.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
        p.add(c);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        return p;
    }

    private JComponent general() {
        JPanel body = stack();
        String[] codes = {"auto", "ko", "en"};
        JComboBox<String> language = new JComboBox<>(new String[]{
                I18n.t("settings.language.auto"), "한국어", "English"});
        for (int i = 0; i < codes.length; i++) {
            if (codes[i].equals(controller.settings.language)) language.setSelectedIndex(i);
        }
        language.setPreferredSize(new Dimension(220, 36));
        JLabel restart = Ui.label(I18n.t("settings.language.restart"), Theme.regular(13f), Theme.INK_MUTED);
        restart.setVisible(false);
        language.addActionListener(e -> {
            controller.settings.language = codes[language.getSelectedIndex()];
            controller.saveSettings();
            restart.setVisible(true);
        });
        body.add(left(Ui.row(12, Ui.label(I18n.t("settings.language"), Theme.regular(14f), Theme.INK), language, restart)));
        body.add(Box.createVerticalStrut(14));

        String[] themes = {"light", "dark"};
        JComboBox<String> theme = new JComboBox<>(new String[]{
                I18n.t("settings.theme.light"), I18n.t("settings.theme.dark")});
        theme.setSelectedIndex("dark".equals(controller.settings.theme) ? 1 : 0);
        theme.setPreferredSize(new Dimension(220, 36));
        JLabel themeRestart = Ui.label(I18n.t("settings.language.restart"), Theme.regular(13f), Theme.INK_MUTED);
        themeRestart.setVisible(false);
        theme.addActionListener(e -> {
            controller.settings.theme = themes[theme.getSelectedIndex()];
            controller.saveSettings();
            themeRestart.setVisible(true);
        });
        body.add(left(Ui.row(12, Ui.label(I18n.t("settings.theme"), Theme.regular(14f), Theme.INK), theme, themeRestart)));
        body.add(Box.createVerticalStrut(14));

        JRadioButton keep = new JRadioButton(I18n.t("settings.whilePlaying.keep"), controller.settings.keepOpen);
        JRadioButton minimize = new JRadioButton(I18n.t("settings.whilePlaying.minimize"), !controller.settings.keepOpen);
        keep.setOpaque(false);
        minimize.setOpaque(false);
        ButtonGroup group = new ButtonGroup();
        group.add(keep);
        group.add(minimize);
        keep.addActionListener(e -> {
            controller.settings.keepOpen = true;
            controller.saveSettings();
        });
        minimize.addActionListener(e -> {
            controller.settings.keepOpen = false;
            controller.saveSettings();
        });
        body.add(left(Ui.row(16, Ui.label(I18n.t("settings.whilePlaying"), Theme.regular(14f), Theme.INK), keep, minimize)));
        return body;
    }

    private JComponent memory() {
        JPanel body = stack();
        JCheckBox auto = new JCheckBox(I18n.t("settings.memory.auto"), controller.settings.memoryMb == null);
        auto.setOpaque(false);
        int initial = controller.settings.memoryMb != null ? controller.settings.memoryMb / 1024 : 4;
        JSlider slider = new JSlider(1, 16, Math.max(1, Math.min(16, initial)));
        slider.setOpaque(false);
        slider.setMajorTickSpacing(1);
        slider.setSnapToTicks(true);
        slider.setPreferredSize(new Dimension(320, 36));
        JLabel value = Ui.label(slider.getValue() + " GB", Theme.semiBold(14f), Theme.INK);
        slider.setEnabled(!auto.isSelected());
        slider.addChangeListener(e -> {
            value.setText(slider.getValue() + " GB");
            if (!slider.getValueIsAdjusting() && !auto.isSelected()) {
                controller.settings.memoryMb = slider.getValue() * 1024;
                controller.saveSettings();
            }
        });
        auto.addActionListener(e -> {
            slider.setEnabled(!auto.isSelected());
            controller.settings.memoryMb = auto.isSelected() ? null : slider.getValue() * 1024;
            controller.saveSettings();
        });
        body.add(left(auto));
        body.add(Box.createVerticalStrut(8));
        body.add(left(Ui.row(12, slider, value)));
        body.add(Box.createVerticalStrut(6));
        body.add(left(Ui.label(I18n.t("settings.memory.hint"), Theme.regular(13f), Theme.INK_MUTED)));
        return body;
    }

    private JComponent account() {
        JPanel body = stack();
        accountList.setLayout(new BoxLayout(accountList, BoxLayout.Y_AXIS));
        accountList.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(accountList);
        fillAccounts();
        FButton add = new FButton(I18n.t("account.add"), Icons.of(Icons.Kind.PLUS, 16, Theme.ON_ACCENT), FButton.Style.PRIMARY);
        add.addActionListener(e -> navigator.signIn());
        body.add(Box.createVerticalStrut(10));
        body.add(left(add));
        body.add(Box.createVerticalStrut(8));
        body.add(left(Ui.label(I18n.t("settings.account.hint"), Theme.regular(13f), Theme.INK_MUTED)));
        if (BuildInfo.devMode()) {
            JTextField name = new JTextField(controller.settings.offlineName, 16);
            name.setPreferredSize(new Dimension(220, 36));
            JLabel error = Ui.label(" ", Theme.regular(13f), Theme.DANGER);
            name.getDocument().addDocumentListener(new DocumentListener() {
                private void changed() {
                    String v = name.getText().trim();
                    if (v.matches("[A-Za-z0-9_]{3,16}")) {
                        controller.settings.offlineName = v;
                        controller.saveSettings();
                        error.setText(" ");
                    } else {
                        error.setText(I18n.t("settings.offline.invalid"));
                    }
                }

                public void insertUpdate(DocumentEvent e) {
                    changed();
                }

                public void removeUpdate(DocumentEvent e) {
                    changed();
                }

                public void changedUpdate(DocumentEvent e) {
                    changed();
                }
            });
            body.add(Box.createVerticalStrut(16));
            body.add(left(Ui.row(12, Ui.label(I18n.t("settings.offline"), Theme.regular(14f), Theme.INK), name, error)));
            body.add(Box.createVerticalStrut(6));
            body.add(left(Ui.label(I18n.t("settings.offline.hint"), Theme.regular(13f), Theme.INK_MUTED)));
        }
        return body;
    }

    /** One row per Microsoft account: name, where its sign-in is kept, and use / sign-out buttons. */
    private void fillAccounts() {
        accountList.removeAll();
        List<AccountManager.SavedAccount> accounts = controller.microsoftAccounts();
        AccountManager.SavedAccount current = controller.microsoftAccount();
        if (accounts.isEmpty()) {
            accountList.add(left(Ui.label(I18n.t("settings.account.none"), Theme.regular(14f), Theme.INK_MUTED)));
        }
        for (AccountManager.SavedAccount a : accounts) {
            JLabel name = Ui.label(a.name(), Theme.semiBold(14f), Theme.INK);
            boolean secure = controller.accounts.securelyStored(a);
            JLabel where = Ui.label(I18n.t(secure ? "settings.account.secure" : "settings.account.file"), Theme.regular(12f),
                    secure ? Theme.INK_MUTED : Theme.WARN_ICON);
            JPanel texts = stack();
            texts.add(name);
            texts.add(where);
            // Same width for every row, so the buttons line up.
            Dimension column = new Dimension(280, texts.getPreferredSize().height);
            texts.setPreferredSize(column);
            texts.setMaximumSize(column);
            JComponent state;
            if (a.equals(current)) {
                state = new Chip(I18n.t("settings.account.inUse"), Theme.BLUE_50, Theme.BLUE_700);
            } else {
                FButton use = new FButton(I18n.t("settings.account.use"), FButton.Style.GHOST);
                use.addActionListener(e -> controller.useAccount(a.id()));
                state = use;
            }
            FButton out = new FButton(I18n.t("settings.account.signOut"), FButton.Style.DANGER);
            out.addActionListener(e -> {
                int answer = javax.swing.JOptionPane.showConfirmDialog(this, I18n.t("settings.account.signOutConfirm", a.name()),
                        I18n.t("settings.account.signOut"), javax.swing.JOptionPane.OK_CANCEL_OPTION);
                if (answer == javax.swing.JOptionPane.OK_OPTION) controller.signOut(a.id());
            });
            JPanel slot = Ui.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
            slot.add(state);
            Dimension slotSize = new Dimension(96, 38);
            slot.setPreferredSize(slotSize);
            slot.setMaximumSize(slotSize);
            FButton skin = new FButton(I18n.t("skin.button"), FButton.Style.GHOST);
            skin.setToolTipText(I18n.t("skin.title", a.name()));
            skin.addActionListener(e -> SkinDialog.show(this, controller, a));
            accountList.add(left(Ui.row(14, texts, slot, skin, out)));
            accountList.add(Box.createVerticalStrut(8));
        }
        accountList.revalidate();
        accountList.repaint();
    }

    @Override
    public void accountsChanged() {
        fillAccounts();
        // The account card grows or shrinks with the list.
        revalidate();
    }

    private JComponent data() {
        JPanel body = stack();
        JLabel path = Ui.label(controller.launcher.home.root.toString(), Theme.mono(13f), Theme.INK);
        FButton open = new FButton(I18n.t("settings.data.open"), Icons.of(Icons.Kind.FOLDER, 16, Theme.INK_MUTED), FButton.Style.GHOST);
        open.addActionListener(e -> Ui.openFolder(controller.launcher.home.root));
        body.add(left(Ui.row(12, path, open)));
        body.add(Box.createVerticalStrut(6));
        body.add(left(Ui.label(I18n.t("settings.data.hint"), Theme.regular(13f), Theme.INK_MUTED)));
        return body;
    }

    private JComponent backups() {
        JPanel body = stack();
        JCheckBox on = new JCheckBox(I18n.t("settings.backups.on"), controller.settings.worldBackups);
        on.setOpaque(false);
        javax.swing.JSpinner keep = new javax.swing.JSpinner(new javax.swing.SpinnerNumberModel(controller.settings.backupKeep, 1, 50, 1));
        keep.setPreferredSize(new Dimension(72, 34));
        keep.setEnabled(on.isSelected());
        on.addActionListener(e -> {
            controller.settings.worldBackups = on.isSelected();
            keep.setEnabled(on.isSelected());
            controller.saveSettings();
        });
        keep.addChangeListener(e -> {
            controller.settings.backupKeep = (Integer) keep.getValue();
            controller.saveSettings();
        });
        body.add(left(on));
        body.add(Box.createVerticalStrut(8));
        body.add(left(Ui.row(10, Ui.label(I18n.t("settings.backups.keep"), Theme.regular(14f), Theme.INK), keep,
                Ui.label(I18n.t("settings.backups.keepUnit"), Theme.regular(14f), Theme.INK))));
        body.add(Box.createVerticalStrut(6));
        body.add(left(Ui.label(I18n.t("settings.backups.hint"), Theme.regular(13f), Theme.INK_MUTED)));
        return body;
    }

    private JComponent updates() {
        JPanel body = stack();
        JCheckBox auto = new JCheckBox(I18n.t("settings.updates.auto"), controller.settings.checkUpdates);
        auto.setOpaque(false);
        auto.addActionListener(e -> {
            controller.settings.checkUpdates = auto.isSelected();
            controller.saveSettings();
        });
        FButton check = new FButton(I18n.t("settings.updates.check"), Icons.of(Icons.Kind.REFRESH, 16, Theme.INK_MUTED), FButton.Style.GHOST);
        check.addActionListener(e -> {
            dev.ff777.launcher.update.Updater.Release pending = controller.pendingUpdate();
            if (pending != null) {
                dev.ff777.launcher.app.MainWindow.showUpdate(this, controller, pending);
            } else {
                controller.checkForUpdate(true);
            }
        });
        body.add(left(Ui.row(16, auto, check)));
        body.add(Box.createVerticalStrut(6));
        body.add(left(Ui.label(I18n.t(controller.canInstallUpdates() ? "settings.updates.signed" : "settings.updates.manual"),
                Theme.regular(13f), Theme.INK_MUTED)));
        return body;
    }

    private JComponent about() {
        JPanel body = stack();
        body.add(left(Ui.label("FF777 Launcher " + BuildInfo.VERSION + " · " + I18n.t("settings.about.license"),
                Theme.regular(14f), Theme.INK)));
        body.add(Box.createVerticalStrut(6));
        body.add(left(Ui.label(I18n.t("settings.about.disclaimer"), Theme.regular(13f), Theme.INK_MUTED)));
        body.add(Box.createVerticalStrut(4));
        body.add(left(Ui.label(I18n.t("settings.about.font"), Theme.regular(13f), Theme.INK_MUTED)));
        return body;
    }
}

package dev.ff777.launcher.app.pages;

import dev.ff777.launcher.BuildInfo;
import dev.ff777.launcher.app.AppController;
import dev.ff777.launcher.app.I18n;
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

/** Language, memory, account (development), data folder and about. Changes are saved immediately. */
public final class SettingsPage extends JPanel {
    private final AppController controller;

    public SettingsPage(AppController controller) {
        super(new BorderLayout());
        this.controller = controller;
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
        RoundedPanel card = new RoundedPanel(new BorderLayout(0, 12), Theme.WHITE, Theme.LINE);
        card.setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));
        card.add(Ui.label(title, Theme.bold(15f), Theme.INK), BorderLayout.NORTH);
        card.add(body, BorderLayout.CENTER);
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, card.getPreferredSize().height));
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
            body.add(left(Ui.row(12, Ui.label(I18n.t("settings.offline"), Theme.regular(14f), Theme.INK), name, error)));
            body.add(Box.createVerticalStrut(6));
            body.add(left(Ui.label(I18n.t("settings.offline.hint"), Theme.regular(13f), Theme.INK_MUTED)));
        } else {
            body.add(left(Ui.label(I18n.t("notice.signInSoon"), Theme.regular(14f), Theme.INK_MUTED)));
        }
        return body;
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

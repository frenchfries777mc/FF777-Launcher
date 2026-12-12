package dev.ff777.launcher.app.pages;

import dev.ff777.launcher.app.AppController;
import dev.ff777.launcher.app.I18n;
import dev.ff777.launcher.app.ui.Theme;
import dev.ff777.launcher.app.ui.Ui;
import dev.ff777.launcher.instance.Instance;
import dev.ff777.launcher.instance.InstanceCopier;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.Component;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** "Make a copy" and "Take settings from…" for an instance. */
final class InstanceCopyDialogs {
    private InstanceCopyDialogs() {
    }

    /** Asks for the copy's name and whether worlds come along, then starts the copy. */
    static void cloneInstance(Component parent, AppController controller, Instance source) {
        JTextField name = new JTextField(freeName(controller, source.name), 24);
        JCheckBox worlds = new JCheckBox(I18n.t("clone.worlds"), false);
        worlds.setOpaque(false);
        JLabel hint = Ui.wrapped(I18n.t("clone.hint"), Theme.regular(12f), Theme.INK_MUTED, 320);
        JPanel form = column(new JLabel(I18n.t("clone.name")), name, worlds, hint);
        String title = I18n.t("clone.title", source.name);
        while (true) {
            int answer = JOptionPane.showConfirmDialog(parent, form, title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (answer != JOptionPane.OK_OPTION) return;
            String chosen = name.getText().strip();
            if (!controller.nameFree(chosen)) {
                JOptionPane.showMessageDialog(parent, I18n.t("clone.badName"), title, JOptionPane.WARNING_MESSAGE);
                continue;
            }
            controller.cloneInstance(source, chosen, worlds.isSelected());
            return;
        }
    }

    /** "name-copy", then "name-copy-2" and so on, cut to the 64 characters a name may have. */
    static String freeName(AppController controller, String base) {
        for (int n = 1; n < 100; n++) {
            String suffix = n == 1 ? "-copy" : "-copy-" + n;
            String head = base.length() + suffix.length() > 64 ? base.substring(0, 64 - suffix.length()) : base;
            String candidate = head + suffix;
            if (controller.nameFree(candidate)) return candidate;
        }
        return "";
    }

    /** Lets the player pick another instance and which of its settings to take into {@code target}. */
    static void copySettings(Component parent, AppController controller, Instance target) {
        List<Instance> sources = new ArrayList<>();
        for (Instance i : controller.instances()) {
            if (!i.name.equals(target.name)) sources.add(i);
        }
        String title = I18n.t("copySettings.title", target.name);
        if (sources.isEmpty()) {
            JOptionPane.showMessageDialog(parent, I18n.t("copySettings.none"), title, JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JComboBox<String> from = new JComboBox<>();
        for (Instance i : sources) from.addItem(i.name + "  (" + i.gameVersion + ")");
        Map<InstanceCopier.Part, JCheckBox> boxes = new EnumMap<>(InstanceCopier.Part.class);
        for (InstanceCopier.Part part : InstanceCopier.Part.values()) {
            JCheckBox box = new JCheckBox(I18n.t("copySettings.part." + part.name().toLowerCase(java.util.Locale.ROOT)));
            box.setOpaque(false);
            boxes.put(part, box);
        }
        Runnable update = () -> {
            List<InstanceCopier.Part> present = controller.settingsIn(sources.get(from.getSelectedIndex()));
            for (Map.Entry<InstanceCopier.Part, JCheckBox> e : boxes.entrySet()) {
                boolean has = present.contains(e.getKey());
                e.getValue().setEnabled(has);
                e.getValue().setSelected(has);
            }
        };
        from.addActionListener(e -> update.run());
        update.run();
        JLabel hint = Ui.wrapped(I18n.t("copySettings.hint"), Theme.regular(12f), Theme.INK_MUTED, 340);
        List<JComponent> parts = new ArrayList<>();
        parts.add(new JLabel(I18n.t("copySettings.from")));
        parts.add(from);
        parts.addAll(boxes.values());
        parts.add(hint);
        JPanel form = column(parts.toArray(JComponent[]::new));
        while (true) {
            int answer = JOptionPane.showConfirmDialog(parent, form, title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (answer != JOptionPane.OK_OPTION) return;
            Set<InstanceCopier.Part> chosen = EnumSet.noneOf(InstanceCopier.Part.class);
            boxes.forEach((part, box) -> {
                if (box.isEnabled() && box.isSelected()) chosen.add(part);
            });
            if (chosen.isEmpty()) {
                JOptionPane.showMessageDialog(parent, I18n.t("copySettings.pick"), title, JOptionPane.WARNING_MESSAGE);
                continue;
            }
            Instance source = sources.get(from.getSelectedIndex());
            controller.copySettings(source, target, chosen, result -> controller.notice(summary(source, target, result)));
            return;
        }
    }

    private static String summary(Instance source, Instance target, InstanceCopier.Result result) {
        List<String> names = new ArrayList<>();
        result.copied().forEach((part, copied) -> {
            if (copied) names.add(I18n.t("copySettings.part." + part.name().toLowerCase(java.util.Locale.ROOT)));
        });
        String text = names.isEmpty() ? I18n.t("copySettings.nothing")
                : I18n.t("copySettings.done", String.join(", ", names), source.name, target.name);
        if (result.keysTranslated() > 0 || result.keysDropped() > 0) {
            text += " " + I18n.t("copySettings.keys", result.keysTranslated(), result.keysDropped());
        }
        return text;
    }

    private static JPanel column(JComponent... items) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        for (JComponent c : items) {
            c.setAlignmentX(Component.LEFT_ALIGNMENT);
            if (c instanceof JLabel || c instanceof JCheckBox) c.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));
            p.add(c);
        }
        return p;
    }
}

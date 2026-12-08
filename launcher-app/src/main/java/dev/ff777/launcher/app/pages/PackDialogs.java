package dev.ff777.launcher.app.pages;

import dev.ff777.launcher.app.AppController;
import dev.ff777.launcher.app.I18n;
import dev.ff777.launcher.app.ui.Theme;
import dev.ff777.launcher.app.ui.Ui;
import dev.ff777.launcher.instance.Instance;
import dev.ff777.launcher.instance.InstanceStore;
import dev.ff777.launcher.mods.Mrpack;

import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

/** Export to and import from Modrinth packs (.mrpack). */
final class PackDialogs {
    private PackDialogs() {
    }

    static void exportPack(JComponent parent, AppController controller, Instance instance) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(I18n.t("export.title", instance.name));
        chooser.setFileFilter(new FileNameExtensionFilter("Modrinth pack (.mrpack)", "mrpack"));
        chooser.setSelectedFile(new File(System.getProperty("user.home"), instance.name + ".mrpack"));
        JCheckBox options = new JCheckBox(I18n.t("export.options"));
        JPanel accessory = new JPanel(new BorderLayout(0, 8));
        accessory.add(options, BorderLayout.NORTH);
        accessory.add(Ui.wrapped(I18n.t("export.hint"), Theme.regular(12f), Theme.INK_MUTED, 200), BorderLayout.CENTER);
        accessory.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 12, 0, 0));
        chooser.setAccessory(accessory);
        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) return;
        Path out = chooser.getSelectedFile().toPath();
        if (!out.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".mrpack")) {
            out = out.resolveSibling(out.getFileName() + ".mrpack");
        }
        if (Files.exists(out)) {
            int answer = JOptionPane.showConfirmDialog(parent, I18n.t("export.overwrite", out.getFileName().toString()),
                    I18n.t("export.title", instance.name), JOptionPane.OK_CANCEL_OPTION);
            if (answer != JOptionPane.OK_OPTION) return;
        }
        controller.exportPack(instance, out, options.isSelected());
    }

    static void importPack(JComponent parent, AppController controller) {
        if (controller.busy()) return;
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(I18n.t("import.title"));
        chooser.setFileFilter(new FileNameExtensionFilter("Modrinth pack (.mrpack)", "mrpack", "zip"));
        if (chooser.showOpenDialog(parent) != JFileChooser.APPROVE_OPTION) return;
        Path file = chooser.getSelectedFile().toPath();
        controller.readPack(file, pack -> confirm(parent, controller, file, pack));
    }

    /** Shows what the pack asks for and lets the player name the new instance. */
    private static void confirm(JComponent parent, AppController controller, Path file, Mrpack.Pack pack) {
        JTextField name = new JTextField(suggestName(pack.name(), controller), 24);
        String loader = switch (pack.loader()) {
            case "fabric" -> "Fabric " + nullToEmpty(pack.loaderVersion());
            case "legacy-fabric" -> "Legacy Fabric " + nullToEmpty(pack.loaderVersion());
            default -> I18n.t("loader.vanilla");
        };
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(3, 0, 3, 12);
        c.anchor = GridBagConstraints.WEST;
        String[][] rows = {
                {I18n.t("import.pack"), pack.name()},
                {I18n.t("import.version"), "Minecraft " + pack.gameVersion() + " · " + loader},
                {I18n.t("import.files"), I18n.t("import.filesValue", pack.files().size(), pack.overrides())},
        };
        int r = 0;
        for (String[] row : rows) {
            c.gridx = 0;
            c.gridy = r;
            form.add(new JLabel(row[0]), c);
            c.gridx = 1;
            form.add(Ui.label(row[1], Theme.semiBold(13f), Theme.INK), c);
            r++;
        }
        c.gridx = 0;
        c.gridy = r;
        form.add(new JLabel(I18n.t("import.name")), c);
        c.gridx = 1;
        form.add(name, c);
        c.gridy = ++r;
        form.add(Ui.wrapped(I18n.t("import.hint"), Theme.regular(12f), Theme.INK_MUTED, 320), c);

        while (true) {
            int answer = JOptionPane.showConfirmDialog(parent, form, I18n.t("import.title"), JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE);
            if (answer != JOptionPane.OK_OPTION) return;
            String chosen = name.getText().strip();
            try {
                InstanceStore.checkName(chosen);
            } catch (IllegalArgumentException e) {
                JOptionPane.showMessageDialog(parent, I18n.t("import.badName"), I18n.t("import.title"), JOptionPane.WARNING_MESSAGE);
                continue;
            }
            if (controller.launcher.instances.exists(chosen)) {
                JOptionPane.showMessageDialog(parent, I18n.t("import.exists", chosen), I18n.t("import.title"), JOptionPane.WARNING_MESSAGE);
                continue;
            }
            controller.importPack(file, pack, chosen);
            return;
        }
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    /** The pack's name as an instance name (letters, digits, '.', '_', '-'), numbered if taken. */
    static String suggestName(String packName, AppController controller) {
        String base = packName == null ? "" : packName.replaceAll("[^A-Za-z0-9._-]+", "-").replaceAll("^[^A-Za-z0-9]+", "");
        if (base.length() > 56) base = base.substring(0, 56);
        if (base.isEmpty()) base = "modpack";
        String name = base;
        for (int n = 2; controller.launcher.instances.exists(name); n++) name = base + "-" + n;
        return name;
    }
}

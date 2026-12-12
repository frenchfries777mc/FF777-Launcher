package dev.ff777.launcher.app.pages;

import dev.ff777.launcher.app.AppController;
import dev.ff777.launcher.app.Fmt;
import dev.ff777.launcher.app.I18n;
import dev.ff777.launcher.app.ui.FButton;
import dev.ff777.launcher.app.ui.Icons;
import dev.ff777.launcher.app.ui.Theme;
import dev.ff777.launcher.app.ui.Ui;
import dev.ff777.launcher.instance.Instance;
import dev.ff777.launcher.instance.WorldBackups;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Window;
import java.text.DateFormat;
import java.util.Date;
import java.util.List;

/** World backups of one instance: restore one as a new world, back up now, or open the folder. */
final class BackupsDialog {
    private BackupsDialog() {
    }

    static void show(JComponent parent, AppController controller, Instance instance) {
        Window owner = SwingUtilities.getWindowAncestor(parent);
        JDialog dialog = new JDialog(owner, I18n.t("backups.title", instance.name), JDialog.ModalityType.APPLICATION_MODAL);
        DefaultListModel<WorldBackups.Backup> model = new DefaultListModel<>();
        JList<WorldBackups.Backup> list = new JList<>(model);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        DateFormat format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT,
                "ko".equals(I18n.language()) ? java.util.Locale.KOREAN : java.util.Locale.ENGLISH);
        list.setCellRenderer((l, b, index, selected, focus) -> {
            JLabel label = new JLabel(b.world() + "   ·   " + format.format(new Date(b.time())) + "   ·   " + Fmt.size(b.size()));
            label.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
            label.setOpaque(true);
            label.setBackground(selected ? Theme.BLUE_50 : Theme.WHITE);
            label.setForeground(Theme.INK);
            return label;
        });
        JLabel empty = Ui.label(" ", Theme.regular(13f), Theme.INK_MUTED);
        Runnable reload = () -> {
            model.clear();
            List<WorldBackups.Backup> all = controller.backups(instance);
            all.forEach(model::addElement);
            empty.setText(all.isEmpty() ? I18n.t("backups.empty") : I18n.t("backups.count", all.size()));
        };
        reload.run();

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(Theme.WHITE);
        root.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        JPanel top = Ui.transparent(new BorderLayout(0, 6));
        top.add(Ui.wrapped(I18n.t("backups.hint", controller.settings.backupKeep), Theme.regular(13f), Theme.INK_MUTED, 520),
                BorderLayout.NORTH);
        top.add(empty, BorderLayout.SOUTH);
        root.add(top, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(list);
        scroll.setPreferredSize(new Dimension(580, 260));
        root.add(scroll, BorderLayout.CENTER);

        boolean canChange = controller.canChange(instance);
        FButton restore = new FButton(I18n.t("backups.restore"), Icons.of(Icons.Kind.REFRESH, 16, Theme.ON_ACCENT), FButton.Style.PRIMARY);
        restore.setEnabled(false);
        list.addListSelectionListener(e -> restore.setEnabled(canChange && list.getSelectedValue() != null));
        restore.setToolTipText(canChange ? null : I18n.t("backups.running"));
        restore.addActionListener(e -> {
            WorldBackups.Backup b = list.getSelectedValue();
            if (b == null) return;
            int answer = JOptionPane.showConfirmDialog(dialog, I18n.t("backups.restore.confirm", b.world()),
                    I18n.t("backups.restore"), JOptionPane.OK_CANCEL_OPTION);
            if (answer == JOptionPane.OK_OPTION) controller.restoreBackup(instance, b, null);
        });
        FButton now = new FButton(I18n.t("backups.now"), Icons.of(Icons.Kind.ARCHIVE, 16, Theme.INK_MUTED), FButton.Style.GHOST);
        now.setEnabled(canChange);
        now.setToolTipText(canChange ? null : I18n.t("backups.running"));
        now.addActionListener(e -> controller.backupNow(instance, reload));
        FButton folder = new FButton(I18n.t("action.openFolder"), Icons.of(Icons.Kind.FOLDER, 16, Theme.INK_MUTED), FButton.Style.GHOST);
        folder.addActionListener(e -> Ui.openFolder(controller.backupsDir(instance)));
        FButton close = new FButton(I18n.t("dialog.close"), FButton.Style.GHOST);
        close.addActionListener(e -> dialog.dispose());
        JPanel buttons = Ui.transparent(new BorderLayout());
        buttons.add(Ui.row(10, restore, now, folder), BorderLayout.WEST);
        buttons.add(close, BorderLayout.EAST);
        root.add(buttons, BorderLayout.SOUTH);
        dialog.setContentPane(root);
        dialog.pack();
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

}

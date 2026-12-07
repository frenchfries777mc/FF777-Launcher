package dev.ff777.launcher.app;

import dev.ff777.launcher.app.ui.FButton;
import dev.ff777.launcher.app.ui.Theme;
import dev.ff777.launcher.app.ui.Ui;
import dev.ff777.launcher.instance.InstanceStore;
import dev.ff777.launcher.version.VersionManifest;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.WindowConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;

/** Asks for a version, a name and the loader, then starts the install. */
public final class NewInstanceDialog extends JDialog {
    private static final String[] LOADERS = {"auto", "fabric", "legacy-fabric", "none"};

    private final AppController controller;
    private final JComboBox<String> version = new JComboBox<>();
    private final JCheckBox snapshots = new JCheckBox();
    private final JTextField name = new JTextField();
    private final JComboBox<String> loader = new JComboBox<>();
    private final JCheckBox optimization = new JCheckBox();
    private final JLabel ff777 = new JLabel();
    private final JLabel error = Ui.label(" ", Theme.regular(13f), Theme.DANGER);
    private final FButton create = new FButton("", FButton.Style.PRIMARY);
    private VersionManifest manifest;
    private boolean nameEdited;
    private boolean filling;

    public NewInstanceDialog(Window owner, AppController controller) {
        super(owner, I18n.t("new.title"), ModalityType.APPLICATION_MODAL);
        this.controller = controller;
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.WHITE);
        root.setBorder(BorderFactory.createEmptyBorder(24, 28, 22, 28));

        JPanel head = Ui.transparent(null);
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        head.add(Ui.label(I18n.t("new.title"), Theme.bold(22f), Theme.INK));
        head.add(Box.createVerticalStrut(4));
        head.add(Ui.label(I18n.t("new.subtitle"), Theme.regular(14f), Theme.INK_MUTED));
        head.setBorder(BorderFactory.createEmptyBorder(0, 0, 20, 0));
        root.add(head, BorderLayout.NORTH);

        JPanel form = Ui.transparent(null);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));

        version.addItem(I18n.t("new.loading"));
        version.setEnabled(false);
        snapshots.setText(I18n.t("new.snapshots"));
        snapshots.setOpaque(false);
        snapshots.addActionListener(e -> fillVersions());
        form.add(field(I18n.t("new.version"), Ui.row(12, sized(version, 220), snapshots)));

        form.add(field(I18n.t("new.name"), sized(name, 220)));
        name.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                edited();
            }

            public void removeUpdate(DocumentEvent e) {
                edited();
            }

            public void changedUpdate(DocumentEvent e) {
                edited();
            }
        });

        loader.addItem(I18n.t("new.loader.auto"));
        loader.addItem("Fabric");
        loader.addItem("Legacy Fabric");
        loader.addItem(I18n.t("new.loader.none"));
        form.add(field(I18n.t("new.loader"), sized(loader, 220)));
        loader.addActionListener(e -> updateHints());

        optimization.setText(I18n.t("new.optimization"));
        optimization.setSelected(true);
        optimization.setOpaque(false);
        optimization.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(optimization);
        form.add(Box.createVerticalStrut(8));
        ff777.setFont(Theme.regular(13f));
        ff777.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(ff777);
        form.add(Box.createVerticalStrut(6));
        error.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(error);
        root.add(form, BorderLayout.CENTER);

        FButton cancel = new FButton(I18n.t("new.cancel"), FButton.Style.GHOST);
        cancel.addActionListener(e -> dispose());
        create.setText(I18n.t("new.create"));
        create.setEnabled(false);
        create.addActionListener(e -> submit());
        JPanel buttons = Ui.transparent(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.add(cancel);
        buttons.add(create);
        buttons.setBorder(BorderFactory.createEmptyBorder(16, 0, 0, 0));
        root.add(buttons, BorderLayout.SOUTH);

        setContentPane(root);
        getRootPane().setDefaultButton(create);
        getRootPane().registerKeyboardAction(e -> dispose(),
                javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        version.addActionListener(e -> {
            if (filling) return;
            if (!nameEdited) suggestName();
            updateHints();
        });
        setSize(560, 520);
        setMinimumSize(new Dimension(520, 480));
        setLocationRelativeTo(owner);

        controller.loadManifest(m -> {
            manifest = m;
            fillVersions();
        });
    }

    private static JComponent sized(JComponent c, int width) {
        c.setPreferredSize(new Dimension(width, 36));
        c.setMaximumSize(new Dimension(width, 36));
        return c;
    }

    private static JComponent field(String label, JComponent input) {
        JPanel p = Ui.transparent(null);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        JLabel l = Ui.label(label, Theme.semiBold(13f), Theme.INK);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(l);
        p.add(Box.createVerticalStrut(6));
        JPanel wrap = Ui.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
        wrap.add(input);
        wrap.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(wrap);
        p.add(Box.createVerticalStrut(14));
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        return p;
    }

    private void fillVersions() {
        if (manifest == null) return;
        filling = true;
        String previous = version.isEnabled() ? (String) version.getSelectedItem() : null;
        version.removeAllItems();
        for (VersionManifest.Entry e : manifest.versions) {
            if ("release".equals(e.type()) || (snapshots.isSelected() && "snapshot".equals(e.type()))) version.addItem(e.id());
        }
        version.setEnabled(true);
        version.setSelectedItem(previous != null ? previous : manifest.latestRelease);
        filling = false;
        create.setEnabled(true);
        if (!nameEdited) suggestName();
        updateHints();
    }

    private void suggestName() {
        String v = (String) version.getSelectedItem();
        if (v == null) return;
        String base = v.replaceAll("[^A-Za-z0-9._-]", "-");
        String candidate = base;
        int n = 2;
        while (controller.launcher.instances.exists(candidate)) candidate = base + "-" + n++;
        filling = true;
        name.setText(candidate);
        filling = false;
    }

    private void edited() {
        if (!filling) nameEdited = true;
        validateName();
    }

    private boolean validateName() {
        String n = name.getText().trim();
        try {
            InstanceStore.checkName(n);
        } catch (IllegalArgumentException e) {
            error.setText(I18n.t("new.name.invalid"));
            return false;
        }
        if (controller.launcher.instances.exists(n)) {
            error.setText(I18n.t("new.name.taken"));
            return false;
        }
        error.setText(" ");
        return true;
    }

    private void updateHints() {
        String v = (String) version.getSelectedItem();
        String l = LOADERS[Math.max(0, loader.getSelectedIndex())];
        boolean vanilla = l.equals("none");
        // Sodium, Lithium and Iris are Fabric mods: not for Legacy Fabric, nor for "auto" on pre-Fabric versions.
        boolean legacy = l.equals("legacy-fabric") || (l.equals("auto") && predatesFabric(v));
        optimization.setEnabled(!vanilla && !legacy);
        if (BundledMods.supports(v) && !vanilla) {
            ff777.setForeground(Theme.SUCCESS);
            ff777.setText("● " + I18n.t("new.ff777.included"));
        } else {
            ff777.setForeground(Theme.INK_MUTED);
            ff777.setText(I18n.t("new.ff777.soon"));
        }
    }

    /** Fabric supports Minecraft from snapshot 18w43b (2018-10-24); older versions get Legacy Fabric or nothing. */
    private boolean predatesFabric(String id) {
        if (manifest == null || id == null) return false;
        for (VersionManifest.Entry e : manifest.versions) {
            if (e.id().equals(id)) return e.releaseTime() != null && e.releaseTime().compareTo("2018-10-24") < 0;
        }
        return false;
    }

    private void submit() {
        if (!validateName() || version.getSelectedItem() == null || !version.isEnabled()) return;
        String l = LOADERS[Math.max(0, loader.getSelectedIndex())];
        controller.install(name.getText().trim(), (String) version.getSelectedItem(), l,
                optimization.isEnabled() && optimization.isSelected(),
                controller.settings.memoryMb, null);
        dispose();
    }
}

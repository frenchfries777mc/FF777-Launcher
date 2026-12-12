package dev.ff777.launcher.app.pages;

import dev.ff777.launcher.app.AppController;
import dev.ff777.launcher.app.I18n;
import dev.ff777.launcher.app.ui.FButton;
import dev.ff777.launcher.app.ui.SkinPreview;
import dev.ff777.launcher.app.ui.Theme;
import dev.ff777.launcher.app.ui.Ui;
import dev.ff777.launcher.auth.AccountManager;
import dev.ff777.launcher.auth.SkinClient;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Shows a Microsoft account's skin and lets the player upload another PNG or go back to the default one. Nothing is
 * sent until "Apply" or "Use the default skin" is pressed. Offline accounts have no skin service, so they never get here.
 */
final class SkinDialog {
    private SkinDialog() {
    }

    static void show(Component parent, AppController controller, AccountManager.SavedAccount account) {
        Window owner = SwingUtilities.getWindowAncestor(parent);
        JDialog dialog = new JDialog(owner, I18n.t("skin.title", account.name()), JDialog.ModalityType.APPLICATION_MODAL);
        SkinPreview preview = new SkinPreview(9);
        JLabel state = Ui.wrapped(I18n.t("skin.loading"), Theme.regular(13f), Theme.INK_MUTED, 300);

        JRadioButton classic = new JRadioButton(I18n.t("skin.classic"));
        JRadioButton slim = new JRadioButton(I18n.t("skin.slim"));
        classic.setOpaque(false);
        slim.setOpaque(false);
        ButtonGroup group = new ButtonGroup();
        group.add(classic);
        group.add(slim);
        boolean wasSlim = "slim".equals(account.skinVariant());
        (wasSlim ? slim : classic).setSelected(true);

        FButton choose = new FButton(I18n.t("skin.choose"), FButton.Style.GHOST);
        FButton apply = new FButton(I18n.t("skin.apply"), FButton.Style.PRIMARY);
        FButton reset = new FButton(I18n.t("skin.reset"), FButton.Style.SUBTLE);
        FButton close = new FButton(I18n.t("dialog.close"), FButton.Style.GHOST);
        apply.setEnabled(false);

        BufferedImage[] current = new BufferedImage[1];
        byte[][] chosen = new byte[1][];
        BufferedImage[] chosenImage = new BufferedImage[1];
        Runnable redraw = () -> preview.show(chosenImage[0] != null ? chosenImage[0] : current[0], slim.isSelected());
        classic.addActionListener(e -> redraw.run());
        slim.addActionListener(e -> redraw.run());

        controller.skin(account, image -> {
            current[0] = image;
            if (chosen[0] == null) state.setText(image == null ? I18n.t("skin.noCurrent") : I18n.t("skin.current"));
            redraw.run();
        });

        choose.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setFileFilter(new FileNameExtensionFilter(I18n.t("skin.pngFiles"), "png"));
            if (chooser.showOpenDialog(dialog) != JFileChooser.APPROVE_OPTION) return;
            Path file = chooser.getSelectedFile().toPath();
            try {
                if (Files.size(file) > SkinClient.MAX_BYTES) throw new SkinClient.SkinException(I18n.t("skin.tooBig"));
                byte[] png = Files.readAllBytes(file);
                SkinClient.checkSkin(png);
                BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
                if (image == null) throw new SkinClient.SkinException(I18n.t("skin.notSkin"));
                chosen[0] = png;
                chosenImage[0] = image;
                state.setText(I18n.t("skin.chosen", file.getFileName().toString()));
                apply.setEnabled(true);
                redraw.run();
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(dialog, I18n.t("skin.notSkin"), I18n.t("skin.choose"), JOptionPane.WARNING_MESSAGE);
            }
        });

        Runnable busy = () -> {
            apply.setEnabled(false);
            reset.setEnabled(false);
            choose.setEnabled(false);
            state.setText(I18n.t("skin.sending"));
        };
        apply.addActionListener(e -> {
            busy.run();
            SkinClient.Variant variant = slim.isSelected() ? SkinClient.Variant.SLIM : SkinClient.Variant.CLASSIC;
            controller.changeSkin(account, chosen[0], variant, saved -> {
                choose.setEnabled(true);
                reset.setEnabled(true);
                if (saved == null) {
                    apply.setEnabled(true);
                    state.setText(I18n.t("skin.failed"));
                    return;
                }
                current[0] = chosenImage[0];
                chosen[0] = null;
                chosenImage[0] = null;
                state.setText(I18n.t("skin.applied"));
                redraw.run();
            });
        });
        reset.addActionListener(e -> {
            int answer = JOptionPane.showConfirmDialog(dialog, I18n.t("skin.reset.confirm"), I18n.t("skin.reset"),
                    JOptionPane.OK_CANCEL_OPTION);
            if (answer != JOptionPane.OK_OPTION) return;
            busy.run();
            controller.resetSkin(account, saved -> {
                choose.setEnabled(true);
                reset.setEnabled(true);
                apply.setEnabled(chosen[0] != null);
                if (saved == null) {
                    state.setText(I18n.t("skin.failed"));
                    return;
                }
                chosen[0] = null;
                chosenImage[0] = null;
                state.setText(I18n.t("skin.resetDone"));
                controller.skin(saved, image -> {
                    current[0] = image;
                    redraw.run();
                });
            });
        });
        close.addActionListener(e -> dialog.dispose());

        JPanel side = Ui.transparent(null);
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        for (Component c : new Component[]{
                Ui.label(I18n.t("skin.model"), Theme.semiBold(14f), Theme.INK), classic, slim,
                Box.createVerticalStrut(12), choose, Box.createVerticalStrut(12), state,
                Box.createVerticalStrut(8),
                Ui.wrapped(I18n.t("skin.hint"), Theme.regular(12f), Theme.INK_MUTED, 300)}) {
            if (c instanceof javax.swing.JComponent j) j.setAlignmentX(Component.LEFT_ALIGNMENT);
            side.add(c);
        }
        JPanel content = new JPanel(new BorderLayout(20, 16));
        content.setBackground(Theme.WHITE);
        content.setBorder(BorderFactory.createEmptyBorder(20, 20, 16, 20));
        content.add(preview, BorderLayout.WEST);
        content.add(side, BorderLayout.CENTER);
        JPanel buttons = Ui.transparent(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.add(reset);
        buttons.add(close);
        buttons.add(apply);
        content.add(buttons, BorderLayout.SOUTH);
        dialog.setContentPane(content);
        dialog.pack();
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }
}

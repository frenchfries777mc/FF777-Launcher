package dev.ff777.launcher.app.pages;

import dev.ff777.launcher.app.AppController;
import dev.ff777.launcher.app.I18n;
import dev.ff777.launcher.app.ui.FButton;
import dev.ff777.launcher.app.ui.Icons;
import dev.ff777.launcher.app.ui.Links;
import dev.ff777.launcher.app.ui.RoundedPanel;
import dev.ff777.launcher.app.ui.Theme;
import dev.ff777.launcher.app.ui.Ui;

import javax.swing.BorderFactory;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.text.BadLocationException;
import java.awt.BorderLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Output of the game and of installs. Keeps the last {@value #MAX_LINES} lines. */
public final class LogsPage extends JPanel implements AppController.Listener {
    private static final int MAX_LINES = 5000;

    private final JTextArea text = new JTextArea();
    private final AppController controller;

    public LogsPage(AppController controller) {
        super(new BorderLayout());
        this.controller = controller;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(28, 32, 20, 32));

        // Copy and clear are icon buttons (with names for screen readers) so the header keeps room for its text.
        FButton copy = iconButton(Icons.Kind.COPY, I18n.t("logs.copy"));
        copy.addActionListener(e -> Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text.getText()), null));
        FButton clear = iconButton(Icons.Kind.TRASH, I18n.t("logs.clear"));
        clear.addActionListener(e -> text.setText(""));
        FButton save = new FButton(I18n.t("logs.save"), Icons.of(Icons.Kind.DOWNLOAD, 16, Theme.INK_MUTED), FButton.Style.GHOST);
        save.setToolTipText(I18n.t("logs.save.tip"));
        save.addActionListener(e -> saveRedacted());
        FButton share = new FButton(I18n.t("logs.share"), Icons.of(Icons.Kind.UPLOAD, 16, Theme.INK_MUTED), FButton.Style.GHOST);
        share.setToolTipText(I18n.t("logs.share.tip"));
        share.addActionListener(e -> share(share));
        add(Ui.header(I18n.t("logs.title"), I18n.t("logs.subtitle"), Ui.row(8, save, share, copy, clear)), BorderLayout.NORTH);

        text.setEditable(false);
        text.setFont(Theme.mono(12.5f));
        text.setForeground(Theme.INK);
        text.setBackground(Theme.WHITE_1);
        text.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        text.setLineWrap(false);
        text.getAccessibleContext().setAccessibleName(I18n.t("logs.title"));
        JScrollPane scroll = new JScrollPane(text);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Theme.WHITE_1);
        RoundedPanel frame = new RoundedPanel(new BorderLayout(), Theme.WHITE_1, Theme.LINE);
        frame.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
        frame.add(scroll, BorderLayout.CENTER);
        add(frame, BorderLayout.CENTER);

        controller.addListener(this);
    }

    private static FButton iconButton(Icons.Kind kind, String name) {
        FButton b = new FButton("", Icons.of(kind, 17, Theme.INK_MUTED), FButton.Style.GHOST);
        b.setPreferredSize(new java.awt.Dimension(42, 38));
        b.setToolTipText(name);
        b.getAccessibleContext().setAccessibleName(name);
        return b;
    }

    /** Writes the log with personal details replaced, to a file the player picks. */
    private void saveRedacted() {
        if (text.getDocument().getLength() == 0) {
            JOptionPane.showMessageDialog(this, I18n.t("logs.empty"), I18n.t("logs.save"), JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new java.io.File("ff777-log.txt"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path file = chooser.getSelectedFile().toPath();
        if (Files.exists(file) && JOptionPane.showConfirmDialog(this, I18n.t("logs.save.overwrite", file.getFileName()),
                I18n.t("logs.save"), JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        try {
            Files.writeString(file, controller.redactor().redact(text.getText()), StandardCharsets.UTF_8);
            controller.notice(I18n.t("logs.saved", file.getFileName()));
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, I18n.t("logs.save.failed", ex.getMessage()), I18n.t("logs.save"), JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Uploads the cleaned log to mclo.gs, only after the player agrees, and shows the link. */
    private void share(FButton button) {
        if (text.getDocument().getLength() == 0) {
            JOptionPane.showMessageDialog(this, I18n.t("logs.empty"), I18n.t("logs.share"), JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        int answer = JOptionPane.showConfirmDialog(this,
                Ui.wrapped(I18n.t("logs.share.confirm"), Theme.regular(13f), Theme.INK, 420),
                I18n.t("logs.share"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (answer != JOptionPane.OK_OPTION) return;
        button.setEnabled(false);
        controller.uploadLog(text.getText(), url -> {
            button.setEnabled(true);
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(url), null);
            Object[] options = {I18n.t("logs.share.open"), I18n.t("dialog.close")};
            int choice = JOptionPane.showOptionDialog(this, I18n.t("logs.share.done", url), I18n.t("logs.share"),
                    JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null, options, options[1]);
            if (choice == 0) Links.open(url);
        }, error -> {
            button.setEnabled(true);
            JOptionPane.showMessageDialog(this, I18n.t("logs.share.failed", error.getMessage()), I18n.t("logs.share"),
                    JOptionPane.ERROR_MESSAGE);
        });
    }

    @Override
    public void gameOutput(List<String> lines) {
        JScrollPane scroll = (JScrollPane) text.getParent().getParent();
        JScrollBar bar = scroll.getVerticalScrollBar();
        boolean atBottom = bar.getValue() + bar.getVisibleAmount() >= bar.getMaximum() - 24;
        StringBuilder sb = new StringBuilder();
        for (String line : lines) sb.append(line).append('\n');
        text.append(sb.toString());
        int excess = text.getLineCount() - MAX_LINES;
        if (excess > 0) {
            try {
                text.replaceRange("", 0, text.getLineEndOffset(excess - 1));
            } catch (BadLocationException ignored) {
                // Keep everything if trimming fails.
            }
        }
        if (atBottom) text.setCaretPosition(text.getDocument().getLength());
    }
}

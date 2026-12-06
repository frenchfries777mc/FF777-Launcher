package dev.ff777.launcher.app.pages;

import dev.ff777.launcher.app.AppController;
import dev.ff777.launcher.app.I18n;
import dev.ff777.launcher.app.ui.FButton;
import dev.ff777.launcher.app.ui.Icons;
import dev.ff777.launcher.app.ui.RoundedPanel;
import dev.ff777.launcher.app.ui.Theme;
import dev.ff777.launcher.app.ui.Ui;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.text.BadLocationException;
import java.awt.BorderLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.util.List;

/** Output of the game and of installs. Keeps the last {@value #MAX_LINES} lines. */
public final class LogsPage extends JPanel implements AppController.Listener {
    private static final int MAX_LINES = 5000;

    private final JTextArea text = new JTextArea();

    public LogsPage(AppController controller) {
        super(new BorderLayout());
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(28, 32, 20, 32));

        FButton copy = new FButton(I18n.t("logs.copy"), Icons.of(Icons.Kind.COPY, 16, Theme.INK_MUTED), FButton.Style.GHOST);
        copy.addActionListener(e -> Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text.getText()), null));
        FButton clear = new FButton(I18n.t("logs.clear"), Icons.of(Icons.Kind.TRASH, 16, Theme.INK_MUTED), FButton.Style.GHOST);
        clear.addActionListener(e -> text.setText(""));
        add(Ui.header(I18n.t("logs.title"), I18n.t("logs.subtitle"), Ui.row(8, copy, clear)), BorderLayout.NORTH);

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

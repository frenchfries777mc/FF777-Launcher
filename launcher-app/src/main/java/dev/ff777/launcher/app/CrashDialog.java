package dev.ff777.launcher.app;

import dev.ff777.launcher.app.ui.FButton;
import dev.ff777.launcher.app.ui.Icons;
import dev.ff777.launcher.app.ui.Links;
import dev.ff777.launcher.app.ui.RoundedPanel;
import dev.ff777.launcher.app.ui.Theme;
import dev.ff777.launcher.app.ui.Ui;
import dev.ff777.launcher.crash.CrashReport;
import dev.ff777.launcher.instance.Instance;
import dev.ff777.launcher.mods.ContentType;
import dev.ff777.launcher.perf.PerformancePreset;
import dev.ff777.launcher.perf.PresetApplier;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.KeyEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Shown when the game stops with an error: what went wrong in plain words, which mod is to blame, and buttons that
 * fix the usual causes (turn a mod off, add a missing one, more memory, shaders off, ...).
 */
public final class CrashDialog extends JDialog {
    private static final int MAX_MODS_NAMED = 3;

    private final AppController controller;
    private final Navigator nav;
    private final String instanceName;
    private final CrashReport report;

    public static void show(MainWindow owner, AppController controller, Navigator nav, String instance, CrashReport report) {
        new CrashDialog(owner, controller, nav, instance, report).setVisible(true);
    }

    private CrashDialog(MainWindow owner, AppController controller, Navigator nav, String instanceName, CrashReport report) {
        super(owner, I18n.t("crash.title"), ModalityType.MODELESS);
        this.controller = controller;
        this.nav = nav;
        this.instanceName = instanceName;
        this.report = report;
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.WHITE);
        root.setBorder(BorderFactory.createEmptyBorder(24, 28, 20, 28));

        JPanel head = Ui.transparent(new BorderLayout(14, 0));
        JLabel icon = new JLabel(Icons.of(Icons.Kind.WARNING, 30, Theme.DANGER));
        icon.setVerticalAlignment(JLabel.TOP);
        head.add(icon, BorderLayout.WEST);
        JPanel titles = Ui.transparent(null);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        JLabel title = Ui.label(I18n.t("crash.title"), Theme.bold(21f), Theme.INK);
        title.setAlignmentX(LEFT_ALIGNMENT);
        titles.add(title);
        titles.add(Box.createVerticalStrut(4));
        JLabel sub = Ui.wrapped(report.hasFindings() ? I18n.t("crash.found", instanceName, report.exitCode())
                : I18n.t("crash.notFound", instanceName, report.exitCode()), Theme.regular(13.5f), Theme.INK_MUTED, 520);
        sub.setAlignmentX(LEFT_ALIGNMENT);
        titles.add(sub);
        head.add(titles, BorderLayout.CENTER);
        head.setBorder(BorderFactory.createEmptyBorder(0, 0, 18, 0));
        root.add(head, BorderLayout.NORTH);

        JPanel list = Ui.transparent(null);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        for (CrashReport.Finding f : report.findings()) {
            JComponent card = finding(f);
            card.setAlignmentX(LEFT_ALIGNMENT);
            list.add(card);
            list.add(Box.createVerticalStrut(12));
        }
        JPanel holder = new dev.ff777.launcher.app.ui.WidthTrackingPanel(new BorderLayout());
        holder.add(list, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(holder);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        root.add(scroll, BorderLayout.CENTER);

        JPanel foot = Ui.transparent(new BorderLayout());
        JPanel left = Ui.transparent(new FlowLayout(FlowLayout.LEFT, 8, 0));
        FButton logs = new FButton(I18n.t("crash.showLogs"), Icons.of(Icons.Kind.LOGS, 14, Theme.INK_MUTED), FButton.Style.SUBTLE);
        logs.addActionListener(e -> {
            nav.show(Navigator.LOGS);
            dispose();
        });
        left.add(logs);
        Path folder = reportFolder();
        if (folder != null) {
            FButton open = new FButton(I18n.t("crash.reportFolder"), Icons.of(Icons.Kind.FOLDER, 14, Theme.INK_MUTED), FButton.Style.SUBTLE);
            open.addActionListener(e -> Ui.openFolder(folder));
            left.add(open);
        }
        FButton copy = new FButton(I18n.t("crash.copy"), Icons.of(Icons.Kind.COPY, 14, Theme.INK_MUTED), FButton.Style.SUBTLE);
        copy.addActionListener(e -> {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(summary()), null);
            copy.setText(I18n.t("crash.copied"));
        });
        left.add(copy);
        foot.add(left, BorderLayout.WEST);
        JPanel right = Ui.transparent(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        FButton close = new FButton(I18n.t("action.close"), FButton.Style.GHOST);
        close.addActionListener(e -> dispose());
        FButton again = new FButton(I18n.t("crash.playAgain"), Icons.of(Icons.Kind.PLAY, 14, Theme.INK), FButton.Style.ACCENT);
        again.addActionListener(e -> {
            Instance i = instance();
            if (i != null) controller.play(i, null);
            dispose();
        });
        right.add(close);
        right.add(again);
        foot.add(right, BorderLayout.EAST);
        foot.setBorder(BorderFactory.createEmptyBorder(16, 0, 0, 0));
        root.add(foot, BorderLayout.SOUTH);

        setContentPane(root);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        pack();
        setSize(new Dimension(Math.max(getWidth(), 700), Math.min(Math.max(getHeight() + 60, 400), 660)));
        setLocationRelativeTo(owner);
    }

    private Instance instance() {
        for (Instance i : controller.instances()) if (i.name.equals(instanceName)) return i;
        return null;
    }

    private Path reportFolder() {
        if (report.crashReport() != null) return report.crashReport().getParent();
        if (report.nativeCrashLog() != null) return report.nativeCrashLog().getParent();
        Instance i = instance();
        if (i == null) return null;
        Path dir = controller.launcher.instances.gameDir(i).resolve("crash-reports");
        return Files.isDirectory(dir) ? dir : null;
    }

    // ---- one finding ------------------------------------------------------------------------------------------

    private JComponent finding(CrashReport.Finding f) {
        boolean unknown = f.kind() == CrashReport.Kind.UNKNOWN;
        RoundedPanel card = new RoundedPanel(new BorderLayout(), unknown ? Theme.WHITE_1 : Theme.DANGER_BG,
                unknown ? Theme.LINE : Theme.alpha(Theme.DANGER, 60));
        card.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
        JPanel body = Ui.transparent(null);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        String key = "crash.kind." + f.kind().name().toLowerCase(Locale.ROOT);
        String mods = modNames(f.mods());
        JLabel title = Ui.label(I18n.t(key, mods), Theme.semiBold(15.5f), Theme.INK);
        body.add(title);
        body.add(Box.createVerticalStrut(5));
        body.add(Ui.wrapped(I18n.t(key + ".text", mods), Theme.regular(13.5f), Theme.INK, 560));
        if (f.evidence() != null && !f.evidence().isBlank()) {
            body.add(Box.createVerticalStrut(8));
            JTextArea evidence = new JTextArea(shorten(f.evidence(), 300));
            evidence.setEditable(false);
            evidence.setLineWrap(true);
            evidence.setWrapStyleWord(true);
            evidence.setFont(Theme.mono(11.5f));
            evidence.setForeground(Theme.INK_MUTED);
            evidence.setBackground(Theme.alpha(Theme.WHITE, 200));
            evidence.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
            evidence.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90));
            evidence.getAccessibleContext().setAccessibleName(I18n.t("crash.evidence"));
            body.add(evidence);
        }
        if (!f.actions().isEmpty()) {
            body.add(Box.createVerticalStrut(12));
            JPanel actions = Ui.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
            boolean first = true;
            for (CrashReport.Action a : f.actions()) {
                FButton b = actionButton(a, f, first);
                if (b == null) continue;
                if (!first) actions.add(Box.createHorizontalStrut(8));
                actions.add(b);
                first = false;
            }
            body.add(actions);
        }
        for (java.awt.Component c : body.getComponents()) ((JComponent) c).setAlignmentX(LEFT_ALIGNMENT);
        card.add(body, BorderLayout.CENTER);
        return card;
    }

    private static String modNames(List<CrashReport.Mod> mods) {
        if (mods.isEmpty()) return I18n.t("crash.aMod");
        List<String> names = new ArrayList<>();
        for (CrashReport.Mod m : mods) {
            if (names.size() == MAX_MODS_NAMED) {
                names.add(I18n.t("crash.andMore", mods.size() - MAX_MODS_NAMED));
                break;
            }
            names.add("‘" + (m.name() != null ? m.name() : m.id()) + "’");
        }
        return String.join(", ", names);
    }

    private FButton actionButton(CrashReport.Action a, CrashReport.Finding f, boolean primary) {
        FButton.Style style = primary ? FButton.Style.PRIMARY : FButton.Style.GHOST;
        Instance instance = instance();
        String label;
        Runnable run;
        switch (a.type()) {
            case DISABLE_MOD -> {
                String name = nameOfFile(f, a.target());
                label = I18n.t("crash.action.disable", name);
                run = () -> controller.change(instance, null, i -> {
                    controller.content().setModEnabled(i, a.target(), false);
                    return null;
                }, x -> controller.notice(I18n.t("notice.disabled", name)), I18n.t("error.toggle", name));
            }
            case INSTALL_MOD -> {
                label = I18n.t("crash.action.install", a.target());
                run = () -> controller.installContent(instance, ContentType.MOD, a.target(), a.target(), null);
            }
            case UPDATE_MODS -> {
                label = I18n.t("crash.action.update");
                run = () -> {
                    nav.show(Navigator.CONTENT);
                    controller.requestContent(ContentType.MOD, true, true);
                    dispose();
                };
            }
            case DISABLE_SHADERS -> {
                label = I18n.t("crash.action.shadersOff");
                run = () -> controller.change(instance, null, i -> PresetApplier.turnOffShaders(controller.launcher.instances.gameDir(i)),
                        x -> controller.notice(I18n.t("notice.shadersOff")), I18n.t("error.preset"));
            }
            case MORE_MEMORY -> {
                int wanted = Integer.parseInt(a.target());
                int target = capMemory(wanted);
                if (instance != null && target <= instance.memoryMb) return null;
                label = I18n.t("crash.action.memory", Fmt.gigabytes(target));
                run = () -> controller.setMemory(instance, target, () -> controller.notice(I18n.t("notice.memory", Fmt.gigabytes(target))));
            }
            case REPAIR -> {
                label = I18n.t("action.repair");
                run = () -> {
                    controller.repair(instance);
                    dispose();
                };
            }
            case DRIVER_PAGE -> {
                if (!Links.allowed(a.target())) return null;
                FButton b = new FButton(I18n.t("crash.action.driver"), Icons.of(Icons.Kind.EXTERNAL, 14, primary ? Theme.ON_ACCENT : Theme.INK_MUTED), style);
                b.setToolTipText(a.target());
                b.addActionListener(e -> Links.open(a.target()));
                return b;
            }
            case LOW_PRESET -> {
                label = I18n.t("crash.action.lowPreset");
                run = () -> controller.applyPreset(instance, PerformancePreset.LOW, null);
            }
            default -> {
                return null;
            }
        }
        FButton b = new FButton(label, style);
        boolean running = instance == null || !controller.canChange(instance);
        b.setEnabled(!running);
        b.addActionListener(e -> {
            run.run();
            b.setEnabled(false);
            b.setText(I18n.t("crash.action.done"));
        });
        return b;
    }

    private static String nameOfFile(CrashReport.Finding f, String fileName) {
        for (CrashReport.Mod m : f.mods()) {
            if (fileName.equals(m.fileName())) return m.name() != null ? m.name() : m.id();
        }
        return fileName;
    }

    /** At most what the computer can spare: its memory less 2.5 GiB for the system and the launcher. */
    private int capMemory(int wanted) {
        long total = SystemMemory.totalMb();
        if (total <= 0) return wanted;
        long spare = Math.max(1024, total - 2560);
        int capped = (int) Math.min(wanted, spare);
        return capped / 512 * 512;
    }

    private String summary() {
        StringBuilder s = new StringBuilder();
        s.append("FF777 crash helper — ").append(instanceName).append(", exit code ").append(report.exitCode()).append('\n');
        for (CrashReport.Finding f : report.findings()) {
            s.append("- ").append(f.kind());
            if (!f.mods().isEmpty()) {
                s.append(" (");
                for (int i = 0; i < f.mods().size(); i++) {
                    if (i > 0) s.append(", ");
                    s.append(f.mods().get(i).id());
                }
                s.append(')');
            }
            s.append('\n');
            if (f.evidence() != null) s.append("  ").append(f.evidence().strip()).append('\n');
        }
        return s.toString();
    }

    private static String shorten(String s, int max) {
        String t = s.strip();
        return t.length() <= max ? t : t.substring(0, max - 1) + "…";
    }

    /** Total physical memory of this computer in MiB, or -1. */
    private static final class SystemMemory {
        static long totalMb() {
            if (java.lang.management.ManagementFactory.getOperatingSystemMXBean()
                    instanceof com.sun.management.OperatingSystemMXBean os) {
                return os.getTotalMemorySize() / (1024 * 1024);
            }
            return -1;
        }
    }
}

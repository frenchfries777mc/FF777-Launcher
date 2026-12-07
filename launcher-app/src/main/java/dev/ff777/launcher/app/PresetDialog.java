package dev.ff777.launcher.app;

import dev.ff777.launcher.app.pages.ContentPage;
import dev.ff777.launcher.app.ui.Chip;
import dev.ff777.launcher.app.ui.FButton;
import dev.ff777.launcher.app.ui.Icons;
import dev.ff777.launcher.app.ui.Theme;
import dev.ff777.launcher.app.ui.Ui;
import dev.ff777.launcher.instance.Instance;
import dev.ff777.launcher.mods.ShaderGrade;
import dev.ff777.launcher.perf.PerformancePreset;
import dev.ff777.launcher.perf.SystemInfo;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/** Picks one of three performance presets for an instance, with the one that suits this computer marked. */
public final class PresetDialog extends JDialog {
    private final AppController controller;
    private final Instance instance;
    private final JLabel pc = Ui.label(I18n.t("preset.detecting"), Theme.regular(13f), Theme.INK_MUTED);
    private final Card[] cards = new Card[PerformancePreset.values().length];
    private final FButton apply = new FButton(I18n.t("preset.apply"), FButton.Style.PRIMARY);
    private PerformancePreset chosen;
    private PerformancePreset recommended;

    public static void show(Component parent, AppController controller, Instance instance) {
        new PresetDialog(SwingUtilities.getWindowAncestor(parent), controller, instance).setVisible(true);
    }

    private PresetDialog(java.awt.Window owner, AppController controller, Instance instance) {
        super(owner, I18n.t("preset.title"), ModalityType.APPLICATION_MODAL);
        this.controller = controller;
        this.instance = instance;
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        chosen = PerformancePreset.byId(instance.preset);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.WHITE);
        root.setBorder(BorderFactory.createEmptyBorder(24, 28, 22, 28));

        JPanel head = Ui.transparent(null);
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        head.add(Ui.label(I18n.t("preset.title"), Theme.bold(22f), Theme.INK));
        head.add(Box.createVerticalStrut(4));
        head.add(Ui.label(I18n.t("preset.subtitle", instance.name), Theme.regular(14f), Theme.INK_MUTED));
        head.add(Box.createVerticalStrut(14));
        pc.setIcon(Icons.of(Icons.Kind.GAUGE, 16, Theme.INK_MUTED));
        head.add(pc);
        head.setBorder(BorderFactory.createEmptyBorder(0, 0, 18, 0));
        for (Component c : head.getComponents()) ((JComponent) c).setAlignmentX(LEFT_ALIGNMENT);
        root.add(head, BorderLayout.NORTH);

        JPanel grid = Ui.transparent(new GridLayout(1, 3, 14, 0));
        for (PerformancePreset p : PerformancePreset.values()) {
            Card card = new Card(p);
            cards[p.ordinal()] = card;
            grid.add(card);
        }
        root.add(grid, BorderLayout.CENTER);

        JPanel foot = Ui.transparent(new BorderLayout());
        JLabel note = Ui.wrapped(I18n.t("preset.note"), Theme.regular(12.5f), Theme.INK_MUTED, 430);
        foot.add(note, BorderLayout.CENTER);
        FButton cancel = new FButton(I18n.t("action.cancel"), FButton.Style.GHOST);
        cancel.addActionListener(e -> dispose());
        apply.addActionListener(e -> {
            if (chosen == null) return;
            controller.applyPreset(instance, chosen, null);
            dispose();
        });
        boolean running = !controller.canChange(instance);
        if (running) apply.setToolTipText(I18n.t("content.running"));
        JPanel buttons = Ui.transparent(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.add(cancel);
        buttons.add(apply);
        foot.add(buttons, BorderLayout.EAST);
        foot.setBorder(BorderFactory.createEmptyBorder(20, 0, 0, 0));
        root.add(foot, BorderLayout.SOUTH);

        setContentPane(root);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        getRootPane().setDefaultButton(apply);
        refresh();
        pack();
        setSize(Math.max(getWidth(), 820), getHeight());
        setLocationRelativeTo(owner);

        controller.systemInfo(info -> {
            if (!isDisplayable()) return;
            recommended = info.recommendedPreset();
            if (chosen == null) chosen = recommended;
            pc.setText(describe(info));
            refresh();
        });
    }

    static String describe(SystemInfo info) {
        StringBuilder s = new StringBuilder();
        if (info.memoryMb() > 0) s.append(I18n.t("preset.pc.memory", Fmt.gigabytes(info.memoryMb()))).append("  ·  ");
        s.append(I18n.t("preset.pc.cores", info.cores())).append("  ·  ");
        s.append(info.gpu() == null ? I18n.t("preset.pc.gpuUnknown") : info.gpu());
        s.append("  (").append(I18n.t("preset.tier." + info.tier().name().toLowerCase(java.util.Locale.ROOT))).append(')');
        ShaderGrade max = info.maxShaderGrade();
        s.append("  ·  ").append(max == null ? I18n.t("content.pc.noShaders") : I18n.t("content.pc.upTo", ContentPage.grade(max)));
        return s.toString();
    }

    private void refresh() {
        for (Card c : cards) c.repaintState();
        apply.setEnabled(chosen != null && controller.canChange(instance));
    }

    /** One preset: its name, what it changes, and badges for "recommended" and "current". */
    private final class Card extends JPanel {
        private final PerformancePreset preset;
        private final JPanel badges = Ui.transparent(new FlowLayout(FlowLayout.LEFT, 6, 0));
        private boolean hover;

        Card(PerformancePreset preset) {
            super(null);
            this.preset = preset;
            setOpaque(false);
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
            setFocusable(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            String name = I18n.t("preset." + preset.id());
            getAccessibleContext().setAccessibleName(name);

            JLabel title = Ui.label(name, Theme.bold(17f), Theme.INK);
            add(title);
            add(Box.createVerticalStrut(4));
            add(Ui.wrapped(I18n.t("preset." + preset.id() + ".text"), Theme.regular(12.5f), Theme.INK_MUTED, 200));
            add(Box.createVerticalStrut(12));
            add(fact(I18n.t("preset.fact.render", preset.renderDistance)));
            add(fact(I18n.t("preset.fact.simulation", preset.simulationDistance)));
            add(fact(I18n.t("preset.fact.particles", I18n.t("preset.particles." + preset.particles))));
            add(fact(I18n.t("preset.fact.graphics", I18n.t(preset.fancy ? "preset.graphics.fancy" : "preset.graphics.fast"))));
            add(fact(I18n.t("preset.fact.biomeBlend", preset.biomeBlend)));
            add(Box.createVerticalStrut(12));
            badges.setPreferredSize(new Dimension(200, 24));
            add(badges);
            for (Component c : getComponents()) ((JComponent) c).setAlignmentX(LEFT_ALIGNMENT);

            addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    choose();
                    requestFocusInWindow();
                }

                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }
            });
            addKeyListener(new KeyAdapter() {
                @Override
                public void keyPressed(KeyEvent e) {
                    if (e.getKeyCode() == KeyEvent.VK_SPACE) choose();
                    int move = e.getKeyCode() == KeyEvent.VK_LEFT ? -1 : e.getKeyCode() == KeyEvent.VK_RIGHT ? 1 : 0;
                    if (move != 0) {
                        int i = Math.floorMod(preset.ordinal() + move, cards.length);
                        cards[i].requestFocusInWindow();
                        cards[i].choose();
                    }
                }
            });
            addFocusListener(new FocusAdapter() {
                @Override
                public void focusGained(FocusEvent e) {
                    repaint();
                }

                @Override
                public void focusLost(FocusEvent e) {
                    repaint();
                }
            });
        }

        private JComponent fact(String text) {
            JLabel l = Ui.label("•  " + text, Theme.regular(13f), Theme.INK);
            l.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
            return l;
        }

        void choose() {
            chosen = preset;
            refresh();
        }

        void repaintState() {
            badges.removeAll();
            if (preset == recommended) {
                badges.add(new Chip(I18n.t("preset.recommended"), Theme.alpha(Theme.GOLD_500, 45), new Color(0x854D0E), Theme.GOLD_500));
            }
            if (preset.id().equals(instance.preset)) {
                badges.add(new Chip(I18n.t("preset.current"), Theme.WHITE, Theme.BLUE_700));
            }
            badges.revalidate();
            getAccessibleContext().setAccessibleDescription(preset == chosen ? I18n.t("preset.selected") : null);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.antialias(g);
            boolean selected = preset == chosen;
            RoundRectangle2D shape = new RoundRectangle2D.Float(1, 1, getWidth() - 2, getHeight() - 2, 16, 16);
            g.setColor(selected ? Theme.BLUE_50 : hover ? Theme.WHITE_1 : Theme.WHITE);
            g.fill(shape);
            g.setStroke(new BasicStroke(selected ? 2f : 1f));
            g.setColor(selected ? Theme.BLUE_500 : Theme.LINE);
            g.draw(shape);
            if (isFocusOwner()) {
                g.setStroke(new BasicStroke(2f));
                g.setColor(Theme.alpha(Theme.BLUE_500, 90));
                g.draw(new RoundRectangle2D.Float(3, 3, getWidth() - 6, getHeight() - 6, 13, 13));
            }
            g.dispose();
        }
    }
}

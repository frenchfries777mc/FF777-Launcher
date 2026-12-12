package dev.ff777.launcher.app;

import dev.ff777.launcher.app.pages.ContentPage;
import dev.ff777.launcher.app.ui.Chip;
import dev.ff777.launcher.app.ui.FButton;
import dev.ff777.launcher.app.ui.Icons;
import dev.ff777.launcher.app.ui.Links;
import dev.ff777.launcher.app.ui.Theme;
import dev.ff777.launcher.app.ui.Ui;
import dev.ff777.launcher.instance.Instance;
import dev.ff777.launcher.mods.ContentType;
import dev.ff777.launcher.mods.ModrinthClient;
import dev.ff777.launcher.mods.ShaderGrade;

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
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** A closer look at a Modrinth project: its pictures, what it supports, and a button to install it. */
public final class ProjectDialog extends JDialog {
    private static final int VIEW_W = 640;
    private static final int VIEW_H = 360;

    private final AppController controller;
    private final List<ModrinthClient.GalleryImage> images = new ArrayList<>();
    private final Viewer viewer = new Viewer();
    private final JLabel caption = Ui.label(" ", Theme.regular(12.5f), Theme.INK_MUTED);
    private final FButton previous = new FButton("", Icons.of(Icons.Kind.LEFT, 16, Theme.INK), FButton.Style.GHOST);
    private final FButton next = new FButton("", Icons.of(Icons.Kind.RIGHT, 16, Theme.INK), FButton.Style.GHOST);
    private final JLabel facts = Ui.label(" ", Theme.regular(12.5f), Theme.INK_MUTED);
    private int index;

    public static void show(Component parent, AppController controller, Instance instance, ContentType type,
                            ModrinthClient.SearchHit hit, boolean installed) {
        ProjectDialog d = new ProjectDialog(SwingUtilities.getWindowAncestor(parent), controller, instance, type, hit, installed);
        d.setVisible(true);
    }

    private ProjectDialog(java.awt.Window owner, AppController controller, Instance instance, ContentType type,
                          ModrinthClient.SearchHit hit, boolean installed) {
        super(owner, hit.title(), ModalityType.APPLICATION_MODAL);
        this.controller = controller;
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.WHITE);
        root.setBorder(BorderFactory.createEmptyBorder(22, 26, 20, 26));

        JPanel head = Ui.transparent(new BorderLayout(14, 0));
        head.add(new ContentPage.ProjectIcon(controller, hit.iconUrl(), hit.title(), 52), BorderLayout.WEST);
        JPanel titles = Ui.transparent(null);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        JLabel title = Ui.label(hit.title(), Theme.bold(20f), Theme.INK);
        title.setAlignmentX(LEFT_ALIGNMENT);
        titles.add(title);
        titles.add(Box.createVerticalStrut(3));
        String by = hit.author().isEmpty() ? "" : I18n.t("content.by", hit.author()) + "  ·  ";
        JLabel meta = Ui.label(by + I18n.t("content.downloads", Fmt.count(hit.downloads())), Theme.regular(13f), Theme.INK_MUTED);
        meta.setAlignmentX(LEFT_ALIGNMENT);
        titles.add(meta);
        head.add(titles, BorderLayout.CENTER);
        head.setBorder(BorderFactory.createEmptyBorder(0, 0, 16, 0));
        root.add(head, BorderLayout.NORTH);

        JPanel body = Ui.transparent(null);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        // Start with the picture the search already has, so the dialog is never empty while details load.
        if (hit.featuredImage() != null) images.add(new ModrinthClient.GalleryImage(hit.featuredImage(), null, null));
        viewer.setAlignmentX(LEFT_ALIGNMENT);
        body.add(viewer);
        JPanel nav = Ui.transparent(new BorderLayout(8, 0));
        previous.setToolTipText(I18n.t("project.previous"));
        previous.getAccessibleContext().setAccessibleName(I18n.t("project.previous"));
        next.setToolTipText(I18n.t("project.next"));
        next.getAccessibleContext().setAccessibleName(I18n.t("project.next"));
        previous.setPreferredSize(new Dimension(44, 36));
        next.setPreferredSize(new Dimension(44, 36));
        previous.addActionListener(e -> step(-1));
        next.addActionListener(e -> step(1));
        JPanel arrows = Ui.transparent(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        arrows.add(previous);
        arrows.add(next);
        nav.add(caption, BorderLayout.CENTER);
        nav.add(arrows, BorderLayout.EAST);
        nav.setAlignmentX(LEFT_ALIGNMENT);
        nav.setMaximumSize(new Dimension(VIEW_W, 44));
        nav.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0));
        body.add(nav);

        JPanel chips = Ui.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
        if (type == ContentType.SHADER && hit.shaderGrade().known()) {
            ShaderGrade.Range r = hit.shaderGrade();
            String text = r.lightest() == r.heaviest() ? ContentPage.grade(r.lightest())
                    : ContentPage.grade(r.lightest()) + " ~ " + ContentPage.grade(r.heaviest());
            chips.add(new Chip(I18n.t("project.grade", text), Theme.BLUE_50, Theme.BLUE_700));
            chips.add(Box.createHorizontalStrut(8));
        }
        if (hit.resolution() != null) {
            chips.add(new Chip(hit.resolution(), Theme.BLUE_50, Theme.BLUE_700));
            chips.add(Box.createHorizontalStrut(8));
        }
        if (hit.license() != null && !hit.license().isBlank()) {
            String license = hit.license().startsWith("LicenseRef-") ? I18n.t("project.license.custom") : hit.license();
            chips.add(new Chip(I18n.t("project.license", license), Theme.WHITE_1, Theme.INK_MUTED));
        }
        chips.setAlignmentX(LEFT_ALIGNMENT);
        body.add(chips);
        body.add(Box.createVerticalStrut(10));

        JTextArea description = new JTextArea(hit.description());
        description.setLineWrap(true);
        description.setWrapStyleWord(true);
        description.setEditable(false);
        description.setFocusable(false);
        description.setBorder(BorderFactory.createEmptyBorder());
        description.setOpaque(false);
        description.setFont(Theme.regular(13.5f));
        description.setForeground(Theme.INK);
        description.setAlignmentX(LEFT_ALIGNMENT);
        // Wrap at the picture's width now, so the dialog is sized for the wrapped height.
        description.setSize(VIEW_W, Short.MAX_VALUE);
        Dimension wrapped = new Dimension(VIEW_W, Math.min(description.getPreferredSize().height, 200));
        description.setPreferredSize(wrapped);
        description.setMaximumSize(wrapped);
        body.add(description);
        body.add(Box.createVerticalStrut(8));
        facts.setAlignmentX(LEFT_ALIGNMENT);
        body.add(facts);
        root.add(body, BorderLayout.CENTER);

        FButton open = new FButton(I18n.t("project.openModrinth"), Icons.of(Icons.Kind.EXTERNAL, 14, Theme.INK_MUTED), FButton.Style.GHOST);
        String page = "https://modrinth.com/" + type.modrinthType + "/" + hit.slug();
        open.addActionListener(e -> Links.open(page));
        open.setToolTipText(page);
        FButton close = new FButton(I18n.t("action.close"), FButton.Style.GHOST);
        close.addActionListener(e -> dispose());
        FButton install;
        boolean running = !controller.canChange(instance);
        if (installed) {
            install = new FButton(I18n.t("content.installedButton"), Icons.of(Icons.Kind.CHECK, 14, Theme.SUCCESS), FButton.Style.GHOST);
            install.setEnabled(false);
        } else {
            install = new FButton(I18n.t("project.installTo", instance.name), Icons.of(Icons.Kind.DOWNLOAD, 14, Theme.ON_ACCENT),
                    FButton.Style.PRIMARY);
            install.setEnabled(!running && !controller.busy());
            if (running) install.setToolTipText(I18n.t("content.running"));
            install.addActionListener(e -> {
                controller.installContent(instance, type, hit.projectId(), hit.title(), null);
                dispose();
            });
        }
        JPanel foot = Ui.transparent(new BorderLayout());
        foot.add(open, BorderLayout.WEST);
        JPanel right = Ui.transparent(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        right.add(close);
        right.add(install);
        foot.add(right, BorderLayout.EAST);
        foot.setBorder(BorderFactory.createEmptyBorder(16, 0, 0, 0));
        root.add(foot, BorderLayout.SOUTH);

        JScrollPane scroll = new JScrollPane(root);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        setContentPane(scroll);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        getRootPane().registerKeyboardAction(e -> step(-1), KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        getRootPane().registerKeyboardAction(e -> step(1), KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        getRootPane().setDefaultButton(install.isEnabled() ? install : close);
        refreshGallery();
        pack();
        int maxHeight = owner == null ? 760 : Math.max(480, owner.getHeight() - 40);
        setSize(new Dimension(getWidth(), Math.min(getHeight() + 24, maxHeight)));
        setLocationRelativeTo(owner);

        controller.lookup(() -> controller.content().modrinth().project(hit.projectId()), project -> {
            if (!isDisplayable()) return;
            if (!project.gallery().isEmpty()) {
                images.clear();
                images.addAll(project.gallery());
                index = 0;
            }
            List<String> versions = project.gameVersions();
            String range = versions.isEmpty() ? null
                    : versions.size() == 1 ? versions.get(0) : versions.get(0) + " – " + versions.get(versions.size() - 1);
            StringBuilder text = new StringBuilder();
            if (range != null) text.append(I18n.t("project.versions", range));
            if (!project.loaders().isEmpty()) {
                if (!text.isEmpty()) text.append("  ·  ");
                text.append(String.join(", ", project.loaders()));
            }
            facts.setText(text.isEmpty() ? " " : text.toString());
            refreshGallery();
        }, e -> {
            if (isDisplayable()) facts.setText(I18n.t("project.detailsFailed"));
        });
    }

    private void step(int delta) {
        if (images.size() < 2) return;
        index = Math.floorMod(index + delta, images.size());
        refreshGallery();
    }

    private void refreshGallery() {
        boolean several = images.size() > 1;
        previous.setVisible(several);
        next.setVisible(several);
        if (images.isEmpty()) {
            caption.setText(I18n.t("project.noImages"));
        } else {
            ModrinthClient.GalleryImage img = images.get(index);
            String count = several ? (index + 1) + " / " + images.size() : "";
            String t = img.title() == null || img.title().isBlank() ? "" : img.title();
            caption.setText(count.isEmpty() && t.isEmpty() ? " " : count + (count.isEmpty() || t.isEmpty() ? "" : "  ·  ") + t);
        }
        viewer.repaint();
    }

    /** The current gallery picture, scaled to cover the frame; the small preview shows until the original loads. */
    private final class Viewer extends JPanel {
        Viewer() {
            super(null);
            setOpaque(false);
            Dimension d = new Dimension(VIEW_W, VIEW_H);
            setPreferredSize(d);
            setMaximumSize(d);
            setMinimumSize(d);
            setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    step(e.getX() < getWidth() / 3 ? -1 : 1);
                }
            });
            getAccessibleContext().setAccessibleName(I18n.t("project.gallery"));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.antialias(g);
            RoundRectangle2D shape = new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 16, 16);
            g.setColor(Theme.WHITE_1);
            g.fill(shape);
            BufferedImage image = null;
            if (!images.isEmpty()) {
                ModrinthClient.GalleryImage img = images.get(index);
                image = controller.images().get(img.best(), getWidth(), getHeight(), true, this::repaint);
                if (image == null && img.rawUrl() != null) {
                    image = controller.images().get(img.url(), getWidth(), getHeight(), true, this::repaint);
                }
            }
            if (image != null) {
                java.awt.Shape oldClip = g.getClip();
                g.clip(shape);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                double scale = Math.max(getWidth() / (double) image.getWidth(), getHeight() / (double) image.getHeight());
                int w = (int) Math.round(image.getWidth() * scale);
                int h = (int) Math.round(image.getHeight() * scale);
                g.drawImage(image, (getWidth() - w) / 2, (getHeight() - h) / 2, w, h, null);
                g.setClip(oldClip);
            } else {
                g.setColor(Theme.INK_MUTED);
                g.setFont(Theme.regular(13f));
                String text = images.isEmpty() ? I18n.t("project.noImages") : I18n.t("content.loading");
                var fm = g.getFontMetrics();
                g.drawString(text, (getWidth() - fm.stringWidth(text)) / 2, getHeight() / 2 + fm.getAscent() / 2);
            }
            g.setColor(Theme.LINE);
            g.draw(new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, 16, 16));
            g.dispose();
        }
    }
}

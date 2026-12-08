package dev.ff777.launcher.app.pages;

import dev.ff777.launcher.app.AppController;
import dev.ff777.launcher.app.I18n;
import dev.ff777.launcher.app.ui.FButton;
import dev.ff777.launcher.app.ui.Icons;
import dev.ff777.launcher.app.ui.RoundedPanel;
import dev.ff777.launcher.app.ui.Theme;
import dev.ff777.launcher.app.ui.Ui;
import dev.ff777.launcher.app.ui.WidthTrackingPanel;
import dev.ff777.launcher.instance.Instance;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Screenshots of every instance (or one), newest first, with a larger preview, copy, open and delete. */
public final class ScreenshotsPage extends JPanel implements AppController.Listener {
    private static final int MAX_SHOWN = 120;
    private static final int THUMB_W = 224;
    private static final int THUMB_H = 126;
    private static final int GAP = 14;

    private final AppController controller;
    private final JComboBox<String> filter = new JComboBox<>();
    private final JLabel count = Ui.label("", Theme.regular(13f), Theme.INK_MUTED);
    private final JPanel grid = Ui.transparent(new GridLayout(0, 3, GAP, GAP));
    private final WidthTrackingPanel holder = new WidthTrackingPanel(new BorderLayout());
    private final ExecutorService loader = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ff777-thumbnails");
        t.setDaemon(true);
        return t;
    });
    /** Thumbnails by file and modification time; small, so a few hundred stay in memory. */
    private final Map<String, BufferedImage> thumbs = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, BufferedImage> eldest) {
            return size() > 400;
        }
    };
    private boolean updating;
    private int generation;

    /** One screenshot file. */
    private record Shot(Path file, String instance, long modified) {
    }

    public ScreenshotsPage(AppController controller) {
        super(new BorderLayout());
        this.controller = controller;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(28, 32, 20, 32));

        filter.setPreferredSize(new Dimension(200, 36));
        filter.addActionListener(e -> {
            if (!updating) reload();
        });
        FButton folder = new FButton(I18n.t("action.openFolder"), Icons.of(Icons.Kind.FOLDER, 16, Theme.INK_MUTED), FButton.Style.GHOST);
        folder.addActionListener(e -> {
            Instance i = filtered();
            if (i == null) i = controller.selected();
            if (i != null) Ui.openFolder(controller.launcher.instances.gameDir(i).resolve("screenshots"));
        });
        FButton refresh = new FButton("", Icons.of(Icons.Kind.REFRESH, 16, Theme.INK_MUTED), FButton.Style.GHOST);
        refresh.setPreferredSize(new Dimension(40, 38));
        refresh.setToolTipText(I18n.t("shots.refresh"));
        refresh.getAccessibleContext().setAccessibleName(I18n.t("shots.refresh"));
        refresh.addActionListener(e -> reload());
        add(Ui.header(I18n.t("shots.title"), I18n.t("shots.subtitle"), Ui.row(10, filter, folder, refresh)), BorderLayout.NORTH);

        JPanel top = Ui.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
        top.setBorder(BorderFactory.createEmptyBorder(0, 2, 12, 0));
        top.add(count);
        holder.add(top, BorderLayout.NORTH);
        holder.add(grid, BorderLayout.CENTER);
        JScrollPane scroll = new JScrollPane(holder);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        scroll.getViewport().addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                int cols = Math.max(1, (scroll.getViewport().getWidth() + GAP) / (THUMB_W + GAP));
                if (((GridLayout) grid.getLayout()).getColumns() != cols) {
                    grid.setLayout(new GridLayout(0, cols, GAP, GAP));
                    grid.revalidate();
                }
            }
        });
        add(scroll, BorderLayout.CENTER);
        controller.addListener(this);
        fillFilter();
    }

    /** Called when the page is shown: screenshots may have been taken since. */
    public void opened() {
        reload();
    }

    @Override
    public void instancesChanged() {
        fillFilter();
    }

    private void fillFilter() {
        updating = true;
        Object current = filter.getSelectedItem();
        filter.removeAllItems();
        filter.addItem(I18n.t("shots.all"));
        for (Instance i : controller.instances()) filter.addItem(i.name);
        if (current != null) filter.setSelectedItem(current);
        if (filter.getSelectedIndex() < 0) filter.setSelectedIndex(0);
        updating = false;
    }

    private Instance filtered() {
        if (filter.getSelectedIndex() <= 0) return null;
        for (Instance i : controller.instances()) {
            if (i.name.equals(filter.getSelectedItem())) return i;
        }
        return null;
    }

    private void reload() {
        int gen = ++generation;
        Instance only = filtered();
        List<Instance> instances = only != null ? List.of(only) : new ArrayList<>(controller.instances());
        loader.submit(() -> {
            List<Shot> shots = new ArrayList<>();
            for (Instance i : instances) {
                Path dir = controller.launcher.instances.gameDir(i).resolve("screenshots");
                if (!Files.isDirectory(dir)) continue;
                try (var files = Files.list(dir)) {
                    for (Path f : (Iterable<Path>) files::iterator) {
                        String n = f.getFileName().toString().toLowerCase(Locale.ROOT);
                        if ((n.endsWith(".png") || n.endsWith(".jpg")) && Files.isRegularFile(f)) {
                            shots.add(new Shot(f, i.name, Files.getLastModifiedTime(f).toMillis()));
                        }
                    }
                } catch (IOException ignored) {
                    // A folder that cannot be read shows nothing.
                }
            }
            shots.sort((a, b) -> Long.compare(b.modified(), a.modified()));
            SwingUtilities.invokeLater(() -> {
                if (gen == generation) show(shots);
            });
        });
    }

    private void show(List<Shot> shots) {
        grid.removeAll();
        if (shots.isEmpty()) {
            count.setText(I18n.t("shots.empty"));
        } else if (shots.size() > MAX_SHOWN) {
            count.setText(I18n.t("shots.countLimited", shots.size(), MAX_SHOWN));
        } else {
            count.setText(I18n.t("shots.count", shots.size()));
        }
        for (Shot s : shots.subList(0, Math.min(MAX_SHOWN, shots.size()))) grid.add(card(s));
        grid.revalidate();
        grid.repaint();
    }

    private JComponent card(Shot shot) {
        RoundedPanel card = new RoundedPanel(new BorderLayout(0, 8), Theme.WHITE, Theme.LINE);
        card.setBorder(BorderFactory.createEmptyBorder(8, 8, 10, 8));
        Thumb thumb = new Thumb(shot);
        card.add(thumb, BorderLayout.CENTER);
        String when = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale()).format(new Date(shot.modified()));
        JPanel texts = Ui.transparent(new BorderLayout());
        texts.add(Ui.label(when, Theme.regular(12f), Theme.INK), BorderLayout.WEST);
        if (filter.getSelectedIndex() <= 0) texts.add(Ui.label(shot.instance(), Theme.regular(12f), Theme.INK_MUTED), BorderLayout.EAST);
        card.add(texts, BorderLayout.SOUTH);
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        card.setToolTipText(shot.file().getFileName().toString());
        MouseAdapter click = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                preview(shot);
            }
        };
        card.addMouseListener(click);
        thumb.addMouseListener(click);
        return card;
    }

    private static Locale locale() {
        return "ko".equals(I18n.language()) ? Locale.KOREAN : Locale.ENGLISH;
    }

    /** A thumbnail that loads itself in the background the first time it is painted. */
    private final class Thumb extends JComponent {
        private final Shot shot;
        private boolean requested;

        Thumb(Shot shot) {
            this.shot = shot;
            setPreferredSize(new Dimension(THUMB_W - 16, THUMB_H));
        }

        private String key() {
            return shot.file() + "|" + shot.modified();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.antialias(g);
            g.setColor(Theme.WHITE_1);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
            BufferedImage img = thumbs.get(key());
            if (img != null) {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                double scale = Math.min(getWidth() / (double) img.getWidth(), getHeight() / (double) img.getHeight());
                int w = (int) (img.getWidth() * scale);
                int h = (int) (img.getHeight() * scale);
                g.setClip(new java.awt.geom.RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 10, 10));
                g.drawImage(img, (getWidth() - w) / 2, (getHeight() - h) / 2, w, h, null);
            } else if (!requested) {
                requested = true;
                String key = key();
                loader.submit(() -> {
                    BufferedImage t = thumbnail(shot.file().toFile(), THUMB_W * 2);
                    SwingUtilities.invokeLater(() -> {
                        if (t != null) thumbs.put(key, t);
                        repaint();
                    });
                });
            }
            g.dispose();
        }
    }

    /** Reads an image scaled down while decoding (subsampling), so big screenshots stay cheap. */
    static BufferedImage thumbnail(File file, int maxWidth) {
        try (ImageInputStream in = ImageIO.createImageInputStream(file)) {
            if (in == null) return null;
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) return null;
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                int width = reader.getWidth(0);
                var param = reader.getDefaultReadParam();
                int step = Math.max(1, width / maxWidth);
                param.setSourceSubsampling(step, step, 0, 0);
                return reader.read(0, param);
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private void preview(Shot shot) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner, shot.file().getFileName().toString(), JDialog.ModalityType.APPLICATION_MODAL);
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(Theme.WHITE);
        root.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        BufferedImage[] full = new BufferedImage[1];
        JComponent view = new JComponent() {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setColor(Theme.BLUE_900);
                g.fillRect(0, 0, getWidth(), getHeight());
                BufferedImage img = full[0] != null ? full[0] : thumbs.get(shot.file() + "|" + shot.modified());
                if (img != null) {
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    double scale = Math.min(getWidth() / (double) img.getWidth(), getHeight() / (double) img.getHeight());
                    int w = (int) (img.getWidth() * scale);
                    int h = (int) (img.getHeight() * scale);
                    g.drawImage(img, (getWidth() - w) / 2, (getHeight() - h) / 2, w, h, null);
                }
                g.dispose();
            }
        };
        view.setPreferredSize(new Dimension(880, 495));
        root.add(view, BorderLayout.CENTER);
        loader.submit(() -> {
            BufferedImage img = thumbnail(shot.file().toFile(), 1920);
            SwingUtilities.invokeLater(() -> {
                full[0] = img;
                view.repaint();
            });
        });

        FButton copy = new FButton(I18n.t("shots.copy"), Icons.of(Icons.Kind.COPY, 16, Theme.INK_MUTED), FButton.Style.GHOST);
        copy.addActionListener(e -> {
            try {
                BufferedImage img = ImageIO.read(shot.file().toFile());
                if (img == null) throw new IOException("unreadable");
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new ImageSelection(img), null);
                controller.notice(I18n.t("shots.copied"));
            } catch (IOException | RuntimeException ex) {
                controller.notice(I18n.t("shots.copyFailed"));
            }
        });
        FButton open = new FButton(I18n.t("shots.open"), Icons.of(Icons.Kind.EXTERNAL, 16, Theme.INK_MUTED), FButton.Style.GHOST);
        open.addActionListener(e -> openFile(shot.file()));
        FButton folder = new FButton(I18n.t("action.openFolder"), Icons.of(Icons.Kind.FOLDER, 16, Theme.INK_MUTED), FButton.Style.GHOST);
        folder.addActionListener(e -> Ui.openFolder(shot.file().getParent()));
        FButton delete = new FButton(I18n.t("shots.delete"), Icons.of(Icons.Kind.TRASH, 16, Theme.DANGER), FButton.Style.DANGER);
        delete.addActionListener(e -> {
            int answer = JOptionPane.showConfirmDialog(dialog, I18n.t("shots.delete.confirm", shot.file().getFileName().toString()),
                    I18n.t("shots.delete"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
            if (answer != JOptionPane.OK_OPTION) return;
            if (delete(shot.file())) {
                dialog.dispose();
                reload();
            } else {
                controller.notice(I18n.t("shots.deleteFailed"));
            }
        });
        FButton close = new FButton(I18n.t("dialog.close"), FButton.Style.PRIMARY);
        close.addActionListener(e -> dialog.dispose());
        JPanel buttons = Ui.transparent(new BorderLayout());
        buttons.add(Ui.row(10, copy, open, folder, delete), BorderLayout.WEST);
        buttons.add(close, BorderLayout.EAST);
        root.add(buttons, BorderLayout.SOUTH);
        dialog.setContentPane(root);
        dialog.pack();
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

    /** Moves the file to the system trash where the desktop supports it, otherwise deletes it. */
    private static boolean delete(Path file) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.MOVE_TO_TRASH)
                    && Desktop.getDesktop().moveToTrash(file.toFile())) {
                return true;
            }
            Files.deleteIfExists(file);
            return true;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    private static void openFile(Path file) {
        Thread t = new Thread(() -> {
            try {
                if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                    Desktop.getDesktop().open(file.toFile());
                } else if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("linux")) {
                    new ProcessBuilder("xdg-open", file.toAbsolutePath().toString()).start();
                }
            } catch (Exception ignored) {
                // No image viewer available.
            }
        }, "ff777-open-file");
        t.setDaemon(true);
        t.start();
    }

    /** An image on the clipboard. */
    private record ImageSelection(Image image) implements Transferable {
        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return new DataFlavor[]{DataFlavor.imageFlavor};
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return DataFlavor.imageFlavor.equals(flavor);
        }

        @Override
        public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
            if (!isDataFlavorSupported(flavor)) throw new UnsupportedFlavorException(flavor);
            return image;
        }
    }
}

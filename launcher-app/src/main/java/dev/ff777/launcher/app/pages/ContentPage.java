package dev.ff777.launcher.app.pages;

import dev.ff777.launcher.app.AppController;
import dev.ff777.launcher.app.Fmt;
import dev.ff777.launcher.app.I18n;
import dev.ff777.launcher.app.Navigator;
import dev.ff777.launcher.app.ProjectDialog;
import dev.ff777.launcher.app.ui.Chip;
import dev.ff777.launcher.app.ui.FButton;
import dev.ff777.launcher.app.ui.Icons;
import dev.ff777.launcher.app.ui.RoundedPanel;
import dev.ff777.launcher.app.ui.Segmented;
import dev.ff777.launcher.app.ui.Theme;
import dev.ff777.launcher.app.ui.Toggle;
import dev.ff777.launcher.app.ui.Ui;
import dev.ff777.launcher.instance.Instance;
import dev.ff777.launcher.mods.ContentManager;
import dev.ff777.launcher.mods.ContentType;
import dev.ff777.launcher.mods.ModrinthClient;
import dev.ff777.launcher.mods.ShaderGrade;
import dev.ff777.launcher.perf.SystemInfo;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Mods, shader packs and resource packs of the selected instance: find them on Modrinth and install them with what
 * they need, or turn on, update and remove what is installed.
 */
public final class ContentPage extends JPanel implements AppController.Listener {
    private static final ContentType[] TYPES = {ContentType.MOD, ContentType.SHADER, ContentType.RESOURCE_PACK};
    private static final ModrinthClient.Sort[] SORTS = {ModrinthClient.Sort.RELEVANCE, ModrinthClient.Sort.DOWNLOADS,
            ModrinthClient.Sort.FOLLOWS, ModrinthClient.Sort.UPDATED, ModrinthClient.Sort.NEWEST};
    private static final int PAGE = 20;

    private final AppController controller;
    private final Navigator nav;
    private final JLabel subtitle = Ui.label("", Theme.regular(14f), Theme.INK_MUTED);
    private final JComboBox<String> instancePicker = new JComboBox<>();
    private final Segmented types = new Segmented(I18n.t("content.mods"), I18n.t("content.shaders"), I18n.t("content.resourcepacks"));
    private final Segmented views = new Segmented(I18n.t("content.browse"), I18n.t("content.installed"));
    private final JTextField search = new JTextField();
    private final JComboBox<String> sort = new JComboBox<>();
    private final JLabel pcHint = Ui.label("", Theme.regular(12.5f), Theme.INK_MUTED);
    private final CardLayout toolbarCards = new CardLayout();
    private final JPanel toolbar = Ui.transparent(toolbarCards);
    private final JPanel installedBar = Ui.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
    private final JPanel list = Ui.transparent(null);
    private final JScrollPane scroll;
    private final Timer searchDelay;

    private ContentType type = ContentType.MOD;
    private boolean installedView;
    /** Bumped on every request, so an older answer arriving late is ignored. */
    private int generation;
    private final List<ModrinthClient.SearchHit> hits = new ArrayList<>();
    private ModrinthClient.SearchPage lastPage;
    private String browseError;
    private boolean loading;
    private List<ContentManager.Entry> installed;
    private String installedError;
    /** Update results per instance and type, kept until the files change. */
    private final Map<String, ContentManager.UpdateCheck> updateChecks = new HashMap<>();
    private boolean checkingUpdates;
    private boolean updatingPicker;
    private String shownInstance;

    public ContentPage(AppController controller, Navigator nav) {
        super(new BorderLayout());
        this.controller = controller;
        this.nav = nav;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(28, 32, 20, 32));

        FButton presets = new FButton(I18n.t("content.presets"), Icons.of(Icons.Kind.GAUGE, 16, Theme.INK_MUTED), FButton.Style.GHOST);
        presets.addActionListener(e -> {
            Instance i = controller.selected();
            if (i != null) nav.presets(i);
        });
        instancePicker.setPreferredSize(new Dimension(200, 38));
        instancePicker.setMaximumSize(new Dimension(200, 38));
        instancePicker.getAccessibleContext().setAccessibleName(I18n.t("content.instance"));
        instancePicker.addActionListener(e -> {
            if (updatingPicker || instancePicker.getSelectedItem() == null) return;
            controller.select((String) instancePicker.getSelectedItem());
        });
        JPanel header = Ui.transparent(new BorderLayout());
        JPanel titles = Ui.transparent(null);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        JLabel title = Ui.label(I18n.t("content.title"), Theme.bold(24f), Theme.INK);
        title.setAlignmentX(LEFT_ALIGNMENT);
        subtitle.setAlignmentX(LEFT_ALIGNMENT);
        titles.add(title);
        titles.add(Box.createVerticalStrut(4));
        titles.add(subtitle);
        header.add(titles, BorderLayout.WEST);
        JPanel right = Ui.transparent(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.add(instancePicker);
        right.add(presets);
        JPanel rightWrap = Ui.transparent(new BorderLayout());
        rightWrap.add(right, BorderLayout.SOUTH);
        header.add(rightWrap, BorderLayout.EAST);
        header.setBorder(BorderFactory.createEmptyBorder(0, 0, 18, 0));

        types.getAccessibleContext().setAccessibleDescription(I18n.t("content.kind"));
        types.onChange(i -> {
            type = TYPES[i];
            hits.clear();
            lastPage = null;
            search.setText("");
            reload();
        });
        views.onChange(i -> {
            installedView = i == 1;
            reload();
        });
        JPanel tabs = Ui.transparent(new BorderLayout());
        tabs.add(types, BorderLayout.WEST);
        tabs.add(views, BorderLayout.EAST);

        search.putClientProperty("JTextField.placeholderText", I18n.t("content.search"));
        search.putClientProperty("JTextField.leadingIcon", Icons.of(Icons.Kind.SEARCH, 16, Theme.INK_MUTED));
        search.putClientProperty("JTextField.showClearButton", true);
        search.getAccessibleContext().setAccessibleName(I18n.t("content.search"));
        search.setPreferredSize(new Dimension(320, 38));
        searchDelay = new Timer(400, e -> startSearch(false));
        searchDelay.setRepeats(false);
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                searchDelay.restart();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                searchDelay.restart();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                searchDelay.restart();
            }
        });
        search.addActionListener(e -> {
            searchDelay.stop();
            startSearch(false);
        });
        for (ModrinthClient.Sort s : SORTS) sort.addItem(I18n.t("content.sort." + s.index));
        sort.setPreferredSize(new Dimension(150, 38));
        sort.getAccessibleContext().setAccessibleName(I18n.t("content.sort"));
        sort.addActionListener(e -> startSearch(false));
        JPanel browseBar = Ui.transparent(new BorderLayout(10, 0));
        JPanel left = Ui.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
        left.add(search);
        left.add(Box.createHorizontalStrut(10));
        left.add(sort);
        browseBar.add(left, BorderLayout.WEST);
        pcHint.setHorizontalAlignment(JLabel.RIGHT);
        browseBar.add(pcHint, BorderLayout.EAST);
        toolbar.add(browseBar, "browse");
        toolbar.add(installedBar, "installed");
        toolbar.setBorder(BorderFactory.createEmptyBorder(14, 0, 14, 0));

        JPanel top = Ui.transparent(null);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        for (JComponent c : new JComponent[]{header, tabs, toolbar}) {
            c.setAlignmentX(LEFT_ALIGNMENT);
            top.add(c);
        }
        add(top, BorderLayout.NORTH);

        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        JPanel holder = Ui.transparent(new BorderLayout());
        holder.add(list, BorderLayout.NORTH);
        scroll = new JScrollPane(holder);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        add(scroll, BorderLayout.CENTER);

        controller.addListener(this);
        controller.systemInfo(info -> updatePcHint());
        refreshHeader();
    }

    // ---- events -----------------------------------------------------------------------------------------------

    @Override
    public void instancesChanged() {
        refreshHeader();
        Instance i = controller.selected();
        String name = i == null ? null : i.name;
        if (!java.util.Objects.equals(name, shownInstance)) {
            shownInstance = name;
            hits.clear();
            lastPage = null;
            if (isShowing()) reload();
        }
    }

    @Override
    public void gameStateChanged() {
        render();
    }

    @Override
    public void busyChanged() {
        render();
    }

    @Override
    public void contentChanged(String instance) {
        Instance i = controller.selected();
        if (i == null || !i.name.equals(instance)) return;
        updateChecks.keySet().removeIf(k -> k.startsWith(instance + "|"));
        if (installedView) loadInstalled();
        else render();
    }

    @Override
    public void showContent(ContentType wanted, boolean installedTab, boolean checkUpdates) {
        for (int i = 0; i < TYPES.length; i++) if (TYPES[i] == wanted) types.select(i, false);
        type = wanted;
        installedView = installedTab;
        views.select(installedTab ? 1 : 0, false);
        hits.clear();
        lastPage = null;
        reload();
        if (checkUpdates) checkUpdates();
    }

    /** Called when the page becomes visible. */
    public void opened() {
        shownInstance = controller.selected() == null ? null : controller.selected().name;
        reload();
    }

    private void refreshHeader() {
        Instance i = controller.selected();
        updatingPicker = true;
        DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>();
        for (Instance x : controller.instances()) model.addElement(x.name);
        instancePicker.setModel(model);
        if (i != null) instancePicker.setSelectedItem(i.name);
        instancePicker.setVisible(controller.instances().size() > 1);
        updatingPicker = false;
        subtitle.setText(i == null ? I18n.t("content.subtitle.none") : I18n.t("content.subtitle", i.name, HomePage.meta(i)));
    }

    private void updatePcHint() {
        SystemInfo info = systemInfoOrNull();
        if (type != ContentType.SHADER || info == null) {
            pcHint.setText("");
            pcHint.setIcon(null);
            return;
        }
        ShaderGrade max = info.maxShaderGrade();
        pcHint.setIcon(Icons.of(Icons.Kind.GAUGE, 14, max == null ? Theme.DANGER : Theme.INK_MUTED));
        pcHint.setText(max == null ? I18n.t("content.pc.noShaders") : I18n.t("content.pc.upTo", grade(max)));
        pcHint.setToolTipText(info.gpu() == null ? null : info.gpu());
    }

    private SystemInfo cachedInfo;

    private SystemInfo systemInfoOrNull() {
        if (cachedInfo == null) controller.systemInfo(info -> cachedInfo = info);
        return cachedInfo;
    }

    // ---- loading ----------------------------------------------------------------------------------------------

    private void reload() {
        toolbarCards.show(toolbar, installedView ? "installed" : "browse");
        scroll.getVerticalScrollBar().setValue(0);
        updatePcHint();
        if (installedView) loadInstalled();
        else if (hits.isEmpty()) startSearch(false);
        else render();
    }

    private void startSearch(boolean more) {
        Instance instance = controller.selected();
        if (instance == null || installedView || ContentManager.unsupported(instance, type) != null) {
            render();
            return;
        }
        int gen = ++generation;
        if (!more) {
            hits.clear();
            lastPage = null;
            scroll.getVerticalScrollBar().setValue(0);
        }
        loading = true;
        browseError = null;
        render();
        ModrinthClient.SearchQuery q = new ModrinthClient.SearchQuery(search.getText(), type, instance.gameVersion,
                ContentManager.searchLoader(instance, type), SORTS[Math.max(0, sort.getSelectedIndex())],
                more ? hits.size() : 0, PAGE);
        controller.lookup(() -> controller.content().modrinth().search(q), page -> {
            if (gen != generation) return;
            loading = false;
            lastPage = page;
            hits.addAll(page.hits());
            render();
        }, e -> {
            if (gen != generation) return;
            loading = false;
            browseError = I18n.t("content.error.search");
            render();
        });
    }

    private void loadInstalled() {
        Instance instance = controller.selected();
        if (instance == null) {
            render();
            return;
        }
        int gen = ++generation;
        loading = true;
        installedError = null;
        render();
        ContentType t = type;
        controller.lookup(() -> controller.content().list(instance, t), entries -> {
            if (gen != generation) return;
            loading = false;
            installed = entries;
            views.setLabel(1, I18n.t("content.installed.count", entries.size()));
            render();
        }, e -> {
            if (gen != generation) return;
            loading = false;
            installed = null;
            installedError = e.getMessage();
            render();
        });
    }

    private String checkKey(Instance i) {
        return i.name + "|" + type.name();
    }

    private void checkUpdates() {
        Instance instance = controller.selected();
        if (instance == null || checkingUpdates) return;
        checkingUpdates = true;
        render();
        ContentType t = type;
        controller.lookup(() -> controller.content().checkUpdates(instance, t), check -> {
            checkingUpdates = false;
            updateChecks.put(instance.name + "|" + t.name(), check);
            render();
        }, e -> {
            checkingUpdates = false;
            render();
            JOptionPane.showMessageDialog(this, I18n.t("content.error.updates"), I18n.t("error.title"), JOptionPane.WARNING_MESSAGE);
        });
    }

    // ---- rendering --------------------------------------------------------------------------------------------

    private void render() {
        // Rebuilding the rows must not move the list: keep the scroll position, and keep the keyboard focus from
        // jumping to some other row (which would scroll it into view) when the focused button goes away.
        int keep = scroll.getVerticalScrollBar().getValue();
        java.awt.Component focused = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        boolean focusInList = focused != null && SwingUtilities.isDescendingFrom(focused, list);
        if (focusInList) views.requestFocusInWindow();
        list.removeAll();
        Instance instance = controller.selected();
        installedBar.removeAll();
        if (instance == null) {
            message(I18n.t("content.noInstance"), I18n.t("content.noInstance.text"), I18n.t("instances.new"), nav::newInstance);
        } else {
            ContentManager.Unsupported why = ContentManager.unsupported(instance, type);
            boolean running = !controller.canChange(instance);
            if (running) banner(I18n.t("content.running"));
            if (why != null && !(installedView && type == ContentType.RESOURCE_PACK)) {
                unsupported(instance, why);
            } else if (installedView) {
                renderInstalled(instance, running);
            } else {
                renderBrowse(instance, running);
            }
        }
        list.revalidate();
        list.repaint();
        scroll.getVerticalScrollBar().setValue(keep);
        SwingUtilities.invokeLater(() -> scroll.getVerticalScrollBar().setValue(keep));
        installedBar.revalidate();
        installedBar.repaint();
    }

    private void unsupported(Instance instance, ContentManager.Unsupported why) {
        if (why == ContentManager.Unsupported.NO_LOADER) {
            message(I18n.t("content.noLoader"), I18n.t("content.noLoader.text", instance.gameVersion),
                    I18n.t("instances.new"), nav::newInstance);
        } else {
            message(I18n.t("content.noShaders"), I18n.t("content.noShaders.text"), null, null);
        }
    }

    private void renderBrowse(Instance instance, boolean running) {
        Set<String> installedProjects = installedProjects(instance);
        if (browseError != null) {
            message(I18n.t("content.error.title"), browseError, I18n.t("content.retry"), () -> startSearch(false));
            return;
        }
        if (type == ContentType.SHADER && !instance.hasModFile("iris")) banner(I18n.t("content.irisNeeded"));
        for (ModrinthClient.SearchHit hit : hits) {
            add(hitCard(instance, hit, installedProjects.contains(hit.projectId()), running));
        }
        if (loading) {
            add(note(I18n.t("content.loading")));
        } else if (hits.isEmpty()) {
            add(note(I18n.t("content.noResults")));
        } else if (lastPage != null && lastPage.hasMore()) {
            FButton more = new FButton(I18n.t("content.more"), FButton.Style.GHOST);
            more.addActionListener(e -> startSearch(true));
            JPanel row = Ui.transparent(new FlowLayout(FlowLayout.CENTER, 0, 6));
            row.add(more);
            add(row);
        }
    }

    /** Modrinth projects in the instance: recorded installs plus files Modrinth recognised by hash. */
    private Set<String> installedProjects(Instance instance) {
        Set<String> ids = new HashSet<>();
        for (Instance.InstalledMod m : instance.mods) {
            String t = m.type == null ? ContentType.MOD.modrinthType : m.type;
            if (t.equals(type.modrinthType) && m.projectId != null) ids.add(m.projectId);
        }
        ContentManager.UpdateCheck check = updateChecks.get(checkKey(instance));
        if (check != null) check.known().values().forEach(v -> ids.add(v.projectId()));
        return ids;
    }

    private JComponent hitCard(Instance instance, ModrinthClient.SearchHit hit, boolean isInstalled, boolean running) {
        RoundedPanel card = new RoundedPanel(new BorderLayout(14, 0), Theme.WHITE, Theme.LINE);
        card.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 112));
        card.add(new ProjectIcon(controller, hit.iconUrl(), hit.title(), 56), BorderLayout.WEST);

        JPanel texts = Ui.transparent(null);
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        JPanel titleRow = Ui.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
        titleRow.add(Ui.label(hit.title(), Theme.semiBold(15f), Theme.INK));
        if (!hit.author().isEmpty()) titleRow.add(Ui.label("  " + I18n.t("content.by", hit.author()), Theme.regular(12.5f), Theme.INK_MUTED));
        titleRow.setAlignmentX(LEFT_ALIGNMENT);
        texts.add(titleRow);
        texts.add(Box.createVerticalStrut(3));
        JTextArea description = new JTextArea(shorten(hit.description(), 150));
        description.setLineWrap(true);
        description.setWrapStyleWord(true);
        description.setEditable(false);
        description.setFocusable(false);
        description.setOpaque(false);
        description.setRows(2);
        description.setFont(Theme.regular(13f));
        description.setForeground(Theme.INK_MUTED);
        description.setBorder(BorderFactory.createEmptyBorder());
        description.setAlignmentX(LEFT_ALIGNMENT);
        description.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        texts.add(description);
        texts.add(Box.createVerticalStrut(6));
        JPanel meta = Ui.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
        JLabel downloads = Ui.label(I18n.t("content.downloads", Fmt.count(hit.downloads())), Theme.regular(12.5f), Theme.INK_MUTED);
        downloads.setIcon(Icons.of(Icons.Kind.DOWNLOAD, 14, Theme.INK_MUTED));
        meta.add(downloads);
        for (JComponent chip : chips(hit)) {
            meta.add(Box.createHorizontalStrut(8));
            meta.add(chip);
        }
        meta.setAlignmentX(LEFT_ALIGNMENT);
        texts.add(meta);
        card.add(texts, BorderLayout.CENTER);

        FButton action;
        if (isInstalled) {
            action = new FButton(I18n.t("content.installedButton"), Icons.of(Icons.Kind.CHECK, 14, Theme.SUCCESS), FButton.Style.GHOST);
            action.addActionListener(e -> {
                views.select(1, true);
            });
            action.setToolTipText(I18n.t("content.installedHint"));
        } else {
            action = new FButton(I18n.t("content.install"), Icons.of(Icons.Kind.DOWNLOAD, 14, Theme.WHITE), FButton.Style.PRIMARY);
            action.setEnabled(!running && !controller.busy());
            action.addActionListener(e -> controller.installContent(instance, type, hit.projectId(), hit.title(), null));
        }
        action.getAccessibleContext().setAccessibleDescription(hit.title());
        JPanel east = Ui.transparent(new java.awt.GridBagLayout());
        east.add(action);
        card.add(east, BorderLayout.EAST);

        MouseAdapter open = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                ProjectDialog.show(ContentPage.this, controller, instance, type, hit, isInstalled);
            }
        };
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        card.setToolTipText(I18n.t("content.preview"));
        card.addMouseListener(open);
        description.addMouseListener(open);
        return card;
    }

    private List<JComponent> chips(ModrinthClient.SearchHit hit) {
        List<JComponent> out = new ArrayList<>();
        if (type == ContentType.SHADER) {
            ShaderGrade.Range range = hit.shaderGrade();
            if (range.known()) {
                String text = range.lightest() == range.heaviest() ? grade(range.lightest())
                        : grade(range.lightest()) + " ~ " + grade(range.heaviest());
                out.add(new Chip(text, gradeFill(range.lightest()), gradeInk(range.lightest())));
                SystemInfo info = systemInfoOrNull();
                if (info != null) {
                    boolean fits = range.fits(info.maxShaderGrade());
                    out.add(new Chip(fits ? I18n.t("content.fits") : I18n.t("content.tooHeavy"),
                            fits ? Theme.alpha(Theme.SUCCESS, 30) : Theme.alpha(Theme.DANGER, 26),
                            fits ? new Color(0x166534) : new Color(0x991B1B), fits ? Theme.SUCCESS : Theme.DANGER));
                }
            }
        } else if (type == ContentType.RESOURCE_PACK && hit.resolution() != null) {
            out.add(new Chip(hit.resolution(), Theme.BLUE_50, Theme.BLUE_700));
        }
        return out;
    }

    public static String grade(ShaderGrade g) {
        return I18n.t("grade." + g.tag);
    }

    static Color gradeFill(ShaderGrade g) {
        return switch (g) {
            case POTATO, LOW -> Theme.alpha(Theme.SUCCESS, 30);
            case MEDIUM -> Theme.BLUE_50;
            case HIGH -> Theme.alpha(Theme.GOLD_500, 45);
            case SCREENSHOT -> Theme.alpha(Theme.DANGER, 26);
        };
    }

    static Color gradeInk(ShaderGrade g) {
        return switch (g) {
            case POTATO, LOW -> new Color(0x166534);
            case MEDIUM -> Theme.BLUE_700;
            case HIGH -> new Color(0x854D0E);
            case SCREENSHOT -> new Color(0x991B1B);
        };
    }

    private void renderInstalled(Instance instance, boolean running) {
        ContentManager.UpdateCheck check = updateChecks.get(checkKey(instance));
        boolean modrinthType = ContentManager.unsupported(instance, type) == null;
        if (modrinthType) {
            if (check != null && !check.updates().isEmpty()) {
                FButton all = new FButton(I18n.t("content.updateAll", check.updates().size()),
                        Icons.of(Icons.Kind.DOWNLOAD, 14, Theme.WHITE), FButton.Style.PRIMARY);
                all.setEnabled(!running && !controller.busy());
                all.addActionListener(e -> controller.updateContent(instance, type, new ArrayList<>(check.updates().values()), null));
                installedBar.add(all);
                installedBar.add(Box.createHorizontalStrut(10));
            }
            FButton checkButton = new FButton(checkingUpdates ? I18n.t("content.checking") : I18n.t("content.checkUpdates"),
                    Icons.of(Icons.Kind.REFRESH, 14, Theme.INK_MUTED), FButton.Style.GHOST);
            checkButton.setEnabled(!checkingUpdates && installed != null && !installed.isEmpty());
            checkButton.addActionListener(e -> checkUpdates());
            installedBar.add(checkButton);
            installedBar.add(Box.createHorizontalStrut(10));
        }
        FButton folder = new FButton(I18n.t("content.openFolder"), Icons.of(Icons.Kind.FOLDER, 14, Theme.INK_MUTED), FButton.Style.GHOST);
        folder.addActionListener(e -> Ui.openFolder(controller.content().dir(instance, type)));
        installedBar.add(folder);
        if (check != null && check.updates().isEmpty() && !checkingUpdates) {
            installedBar.add(Box.createHorizontalStrut(12));
            JLabel ok = Ui.label(I18n.t("content.upToDate"), Theme.regular(13f), Theme.SUCCESS);
            ok.setIcon(Icons.of(Icons.Kind.CHECK, 14, Theme.SUCCESS));
            JPanel wrap = Ui.transparent(new java.awt.GridBagLayout());
            wrap.add(ok);
            installedBar.add(wrap);
        }

        if (installedError != null) {
            message(I18n.t("content.error.title"), installedError, I18n.t("content.retry"), this::loadInstalled);
            return;
        }
        if (installed == null) {
            add(note(I18n.t("content.loading")));
            return;
        }
        if (installed.isEmpty()) {
            message(I18n.t("content.empty." + type.modrinthType), I18n.t("content.empty.text"), I18n.t("content.browse"),
                    () -> views.select(0, true));
            return;
        }
        if (type == ContentType.SHADER) add(note(I18n.t("content.shaderHint")));
        if (type == ContentType.RESOURCE_PACK) add(note(I18n.t("content.packHint")));
        for (ContentManager.Entry entry : installed) {
            ContentManager.Update update = check == null ? null : check.updates().get(entry.fileName());
            boolean known = entry.fromModrinth() || (check != null && check.known().containsKey(entry.fileName()));
            add(installedRow(instance, entry, update, known, running));
        }
    }

    private JComponent installedRow(Instance instance, ContentManager.Entry entry, ContentManager.Update update,
                                    boolean fromModrinth, boolean running) {
        RoundedPanel row = new RoundedPanel(new BorderLayout(14, 0), Theme.WHITE, Theme.LINE);
        row.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 10));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 72));

        Toggle toggle = new Toggle(entry.active(), I18n.t("content.toggle." + type.modrinthType, entry.title()));
        toggle.setEnabled(!running && (type != ContentType.MOD || !entry.directory()));
        toggle.addActionListener(e -> setActive(instance, entry, toggle.isSelected()));
        JPanel west = Ui.transparent(new java.awt.GridBagLayout());
        west.add(toggle);
        row.add(west, BorderLayout.WEST);

        JPanel texts = Ui.transparent(null);
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        JPanel titleRow = Ui.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
        JLabel name = Ui.label(entry.title(), Theme.semiBold(14.5f), entry.active() ? Theme.INK : Theme.INK_MUTED);
        titleRow.add(name);
        titleRow.add(Box.createHorizontalStrut(8));
        boolean ours = entry.metadata() != null && entry.metadata().id().equals("ff777client");
        if (ours) {
            titleRow.add(new Chip("FF777", Theme.alpha(Theme.GOLD_500, 45), new Color(0x854D0E), Theme.GOLD_500));
        } else {
            titleRow.add(new Chip(fromModrinth ? "Modrinth" : I18n.t("content.manual"),
                    fromModrinth ? Theme.BLUE_50 : Theme.WHITE_1, fromModrinth ? Theme.BLUE_700 : Theme.INK_MUTED));
        }
        if (update != null) {
            titleRow.add(Box.createHorizontalStrut(6));
            titleRow.add(new Chip(I18n.t("content.updateTo", update.latest().versionNumber()), Theme.alpha(Theme.GOLD_500, 45),
                    new Color(0x854D0E), Theme.GOLD_500));
        }
        titleRow.setAlignmentX(LEFT_ALIGNMENT);
        texts.add(Box.createVerticalGlue());
        texts.add(titleRow);
        texts.add(Box.createVerticalStrut(3));
        StringBuilder meta = new StringBuilder();
        if (entry.version() != null) meta.append(entry.version()).append("  ·  ");
        meta.append(entry.fileName());
        if (entry.size() >= 0) meta.append("  ·  ").append(Fmt.size(entry.size()));
        JLabel metaLabel = Ui.label(meta.toString(), Theme.regular(12.5f), Theme.INK_MUTED);
        metaLabel.setAlignmentX(LEFT_ALIGNMENT);
        texts.add(metaLabel);
        texts.add(Box.createVerticalGlue());
        row.add(texts, BorderLayout.CENTER);

        JPanel buttons = Ui.transparent(new FlowLayout(FlowLayout.RIGHT, 6, 4));
        if (update != null) {
            FButton up = new FButton(I18n.t("content.update"), FButton.Style.GHOST);
            up.setEnabled(!running && !controller.busy());
            up.addActionListener(e -> controller.updateContent(instance, type, List.of(update), null));
            buttons.add(up);
        }
        FButton remove = new FButton("", Icons.of(Icons.Kind.TRASH, 16, Theme.INK_MUTED), FButton.Style.SUBTLE);
        remove.setPreferredSize(new Dimension(40, 38));
        remove.setToolTipText(I18n.t("content.remove"));
        remove.getAccessibleContext().setAccessibleName(I18n.t("content.remove") + " " + entry.title());
        remove.setEnabled(!running);
        remove.addActionListener(e -> {
            int answer = JOptionPane.showConfirmDialog(this, I18n.t("content.remove.confirm", entry.title()),
                    I18n.t("content.remove"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
            if (answer != JOptionPane.OK_OPTION) return;
            controller.change(instance, null, i -> {
                controller.content().remove(i, type, entry.fileName(), controller.gameInfo(i));
                return null;
            }, x -> { }, I18n.t("error.remove", entry.title()));
        });
        buttons.add(remove);
        row.add(buttons, BorderLayout.EAST);
        return row;
    }

    private void setActive(Instance instance, ContentManager.Entry entry, boolean on) {
        ContentType t = type;
        controller.change(instance, null, i -> {
            switch (t) {
                case MOD -> controller.content().setModEnabled(i, entry.fileName(), on);
                case SHADER -> controller.content().setShaderActive(i, entry.fileName(), on);
                case RESOURCE_PACK -> controller.content().setResourcePackActive(i, controller.gameInfo(i), entry.fileName(), on);
            }
            return null;
        }, x -> { }, I18n.t("error.toggle", entry.title()));
    }

    // ---- small parts ------------------------------------------------------------------------------------------

    private void add(JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        list.add(c);
        list.add(Box.createVerticalStrut(10));
    }

    private JComponent note(String text) {
        JLabel label = Ui.wrapped(text, Theme.regular(13f), Theme.INK_MUTED, 560);
        label.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
        return label;
    }

    private void banner(String text) {
        RoundedPanel b = new RoundedPanel(new BorderLayout(10, 0), new Color(0xFFF8E1), Theme.alpha(Theme.GOLD_500, 120));
        b.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));
        JLabel icon = new JLabel(Icons.of(Icons.Kind.WARNING, 18, new Color(0x92400E)));
        b.add(icon, BorderLayout.WEST);
        b.add(Ui.wrapped(text, Theme.regular(13f), new Color(0x78350F), 560), BorderLayout.CENTER);
        add(b);
    }

    private void message(String title, String text, String button, Runnable action) {
        JPanel box = Ui.transparent(null);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setBorder(BorderFactory.createEmptyBorder(28, 4, 0, 0));
        JLabel t = Ui.label(title, Theme.semiBold(16f), Theme.INK);
        t.setAlignmentX(LEFT_ALIGNMENT);
        box.add(t);
        box.add(Box.createVerticalStrut(6));
        JLabel x = Ui.wrapped(text, Theme.regular(13.5f), Theme.INK_MUTED, 520);
        x.setAlignmentX(LEFT_ALIGNMENT);
        box.add(x);
        if (button != null) {
            box.add(Box.createVerticalStrut(14));
            FButton b = new FButton(button, FButton.Style.PRIMARY);
            b.addActionListener(e -> action.run());
            b.setAlignmentX(LEFT_ALIGNMENT);
            box.add(b);
        }
        add(box);
    }

    private static String shorten(String s, int max) {
        String one = s.replace('\n', ' ').strip();
        return one.length() <= max ? one : one.substring(0, max - 1).strip() + "…";
    }

    /** A project icon from Modrinth, or the first letter of the title on a soft background while it loads. */
    public static final class ProjectIcon extends JComponent {
        private final AppController controller;
        private final String url;
        private final String title;
        private final int size;

        public ProjectIcon(AppController controller, String url, String title, int size) {
            this.controller = controller;
            this.url = url;
            this.title = title;
            this.size = size;
            setPreferredSize(new Dimension(size, size));
            setMinimumSize(new Dimension(size, size));
            setMaximumSize(new Dimension(size, size));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.antialias(g);
            int y = (getHeight() - size) / 2;
            RoundRectangle2D shape = new RoundRectangle2D.Float(0, y, size, size, 14, 14);
            BufferedImage image = controller.images().get(url, size * 2, size * 2, false, this::repaint);
            g.setColor(Theme.WHITE_1);
            g.fill(shape);
            java.awt.Shape oldClip = g.getClip();
            if (image != null) {
                g.clip(shape);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                int w = image.getWidth() / 2;
                int h = image.getHeight() / 2;
                g.drawImage(image, (size - w) / 2, y + (size - h) / 2, w, h, null);
            } else {
                g.setColor(Theme.BLUE_300);
                g.setFont(Theme.bold(size * 0.4f));
                String letter = title.isEmpty() ? "?" : title.substring(0, 1).toUpperCase();
                var fm = g.getFontMetrics();
                g.drawString(letter, (size - fm.stringWidth(letter)) / 2, y + (size - fm.getHeight()) / 2 + fm.getAscent());
            }
            g.setClip(oldClip);
            g.setColor(Theme.LINE);
            g.draw(new RoundRectangle2D.Float(0.5f, y + 0.5f, size - 1, size - 1, 14, 14));
            g.dispose();
        }
    }
}

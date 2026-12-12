package dev.ff777.launcher.app.pages;

import dev.ff777.launcher.app.AppController;
import dev.ff777.launcher.app.Fmt;
import dev.ff777.launcher.app.I18n;
import dev.ff777.launcher.app.ui.BarChart;
import dev.ff777.launcher.app.ui.RoundedPanel;
import dev.ff777.launcher.app.ui.Theme;
import dev.ff777.launcher.app.ui.Ui;
import dev.ff777.launcher.instance.Instance;
import dev.ff777.launcher.stats.PlayLog;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Play time per day and per instance, from the play log kept on this computer. */
public final class StatsPage extends JPanel implements AppController.Listener {
    private static final int[] PERIOD_DAYS = {7, 30, 365};
    private static final int TOP_INSTANCES = 8;

    private final AppController controller;
    private final JComboBox<String> period = new JComboBox<>();
    private final JComboBox<String> instance = new JComboBox<>();
    private final JPanel tiles = Ui.transparent(new GridLayout(1, 4, 12, 0));
    private final BarChart chart = new BarChart();
    private final JLabel chartTitle = Ui.label("", Theme.semiBold(15f), Theme.INK);
    private final JPanel perInstance = Ui.transparent(null);
    private final JPanel allTime = Ui.transparent(null);
    private PlayLog log;
    private boolean filling;

    public StatsPage(AppController controller) {
        super(new BorderLayout());
        this.controller = controller;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(28, 32, 20, 32));

        period.addItem(I18n.t("stats.period.week"));
        period.addItem(I18n.t("stats.period.month"));
        period.addItem(I18n.t("stats.period.year"));
        period.setSelectedIndex(1);
        period.setPreferredSize(new Dimension(150, 36));
        instance.setPreferredSize(new Dimension(200, 36));
        period.addActionListener(e -> {
            if (!filling) render();
        });
        instance.addActionListener(e -> {
            if (!filling) render();
        });
        add(Ui.header(I18n.t("stats.title"), I18n.t("stats.subtitle"), Ui.row(8, instance, period)), BorderLayout.NORTH);

        JPanel column = Ui.transparent(null);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        tiles.setAlignmentX(Component.LEFT_ALIGNMENT);
        tiles.setMaximumSize(new Dimension(Integer.MAX_VALUE, 92));
        column.add(tiles);
        column.add(Box.createVerticalStrut(14));

        RoundedPanel chartCard = card();
        chartCard.add(chartTitle, BorderLayout.NORTH);
        chart.getAccessibleContext().setAccessibleName(I18n.t("stats.chart"));
        chartCard.add(chart, BorderLayout.CENTER);
        chartCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 300));
        column.add(chartCard);
        column.add(Box.createVerticalStrut(14));

        perInstance.setLayout(new BoxLayout(perInstance, BoxLayout.Y_AXIS));
        RoundedPanel instancesCard = card();
        instancesCard.add(Ui.label(I18n.t("stats.perInstance"), Theme.semiBold(15f), Theme.INK), BorderLayout.NORTH);
        instancesCard.add(perInstance, BorderLayout.CENTER);
        column.add(instancesCard);
        column.add(Box.createVerticalStrut(14));

        allTime.setLayout(new BoxLayout(allTime, BoxLayout.Y_AXIS));
        RoundedPanel allTimeCard = card();
        allTimeCard.add(Ui.label(I18n.t("stats.allTime"), Theme.semiBold(15f), Theme.INK), BorderLayout.NORTH);
        allTimeCard.add(allTime, BorderLayout.CENTER);
        column.add(allTimeCard);

        JPanel holder = Ui.transparent(new BorderLayout());
        holder.add(column, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(holder);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(scroll, BorderLayout.CENTER);

        controller.addListener(this);
    }

    private static RoundedPanel card() {
        RoundedPanel card = new RoundedPanel(new BorderLayout(0, 12), Theme.WHITE, Theme.LINE);
        card.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        return card;
    }

    /** Reads the log again whenever the page is opened. */
    public void opened() {
        controller.playLog(loaded -> {
            log = loaded;
            fillInstances();
            render();
        });
    }

    @Override
    public void instancesChanged() {
        // A game just ended (its time was added) or instances changed: refresh if the page is on screen.
        if (isShowing()) opened();
    }

    private void fillInstances() {
        filling = true;
        Object chosen = instance.getSelectedItem();
        instance.removeAllItems();
        instance.addItem(I18n.t("stats.allInstances"));
        List<String> names = new ArrayList<>(log.instances());
        for (Instance i : controller.instances()) if (!names.contains(i.name)) names.add(i.name);
        names.sort(String.CASE_INSENSITIVE_ORDER);
        for (String n : names) instance.addItem(n);
        if (chosen != null) instance.setSelectedItem(chosen);
        if (instance.getSelectedIndex() < 0) instance.setSelectedIndex(0);
        filling = false;
    }

    private void render() {
        if (log == null) return;
        int days = PERIOD_DAYS[Math.max(0, period.getSelectedIndex())];
        String only = instance.getSelectedIndex() <= 0 ? null : (String) instance.getSelectedItem();
        LocalDate to = LocalDate.now();
        LocalDate from = to.minusDays(days - 1L);
        LinkedHashMap<LocalDate, Long> perDay = only == null ? log.totalsPerDay(from, to) : log.perDay(only, from, to);

        long total = 0;
        int active = 0;
        for (long v : perDay.values()) {
            total += v;
            if (v > 0) active++;
        }
        LinkedHashMap<String, Long> byInstance = log.totalsPerInstance(from, to);
        String top = byInstance.isEmpty() ? "-" : byInstance.keySet().iterator().next();

        tiles.removeAll();
        tiles.add(tile(I18n.t("stats.total"), Fmt.duration(total)));
        tiles.add(tile(I18n.t("stats.activeDays"), I18n.t("stats.days", active, days)));
        tiles.add(tile(I18n.t("stats.average"), active == 0 ? "-" : Fmt.duration(total / active)));
        tiles.add(tile(I18n.t("stats.top"), only != null ? only : top));

        List<BarChart.Bar> bars = new ArrayList<>();
        Locale locale = I18n.KOREAN.equals(I18n.language()) ? Locale.KOREAN : Locale.ENGLISH;
        if (days > 31) {
            chartTitle.setText(I18n.t("stats.chart.months"));
            Map<YearMonth, Long> months = new LinkedHashMap<>();
            YearMonth first = YearMonth.from(to).minusMonths(11);
            for (int m = 0; m < 12; m++) months.put(first.plusMonths(m), 0L);
            perDay.forEach((d, v) -> months.computeIfPresent(YearMonth.from(d), (k, old) -> old + v));
            DateTimeFormatter full = DateTimeFormatter.ofPattern(I18n.t("stats.monthPattern"), locale);
            months.forEach((ym, v) -> bars.add(new BarChart.Bar(ym.getMonth().getDisplayName(TextStyle.SHORT, locale),
                    full.format(ym), v)));
        } else {
            chartTitle.setText(I18n.t("stats.chart.days"));
            DateTimeFormatter shortDay = DateTimeFormatter.ofPattern(days <= 7 ? "E" : "M/d", locale);
            DateTimeFormatter full = DateTimeFormatter.ofPattern(I18n.t("stats.dayPattern"), locale);
            perDay.forEach((d, v) -> bars.add(new BarChart.Bar(shortDay.format(d), full.format(d), v)));
        }
        chart.setData(bars, Fmt::duration);

        perInstance.removeAll();
        if (byInstance.isEmpty()) {
            perInstance.add(left(Ui.wrapped(I18n.t("stats.empty"), Theme.regular(13f), Theme.INK_MUTED, 560)));
        } else {
            long max = byInstance.values().iterator().next();
            int shown = 0;
            long others = 0;
            for (Map.Entry<String, Long> e : byInstance.entrySet()) {
                if (shown < TOP_INSTANCES) {
                    perInstance.add(barRow(e.getKey(), e.getValue(), max, e.getKey().equals(only)));
                    perInstance.add(Box.createVerticalStrut(8));
                    shown++;
                } else {
                    others += e.getValue();
                }
            }
            if (others > 0) perInstance.add(barRow(I18n.t("stats.others"), others, max, false));
        }

        allTime.removeAll();
        List<Instance> instances = new ArrayList<>(controller.instances());
        instances.sort((a, b) -> Long.compare(b.playSeconds, a.playSeconds));
        long allMax = instances.isEmpty() ? 0 : instances.get(0).playSeconds;
        boolean any = false;
        for (Instance i : instances) {
            if (i.playSeconds <= 0) continue;
            allTime.add(barRow(i.name, i.playSeconds, allMax, i.name.equals(only)));
            allTime.add(Box.createVerticalStrut(8));
            any = true;
        }
        if (!any) allTime.add(left(Ui.wrapped(I18n.t("stats.allTime.empty"), Theme.regular(13f), Theme.INK_MUTED, 560)));
        allTime.add(left(Ui.wrapped(I18n.t("stats.allTime.hint"), Theme.regular(12f), Theme.INK_MUTED, 560)));

        revalidate();
        repaint();
    }

    private static JComponent tile(String label, String value) {
        RoundedPanel t = new RoundedPanel(new BorderLayout(0, 6), Theme.WHITE, Theme.LINE);
        t.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        t.add(Ui.label(label, Theme.regular(12.5f), Theme.INK_MUTED), BorderLayout.NORTH);
        JLabel v = Ui.label(value, Theme.bold(22f), Theme.INK);
        v.setToolTipText(value);
        t.add(v, BorderLayout.CENTER);
        return t;
    }

    private static JComponent left(JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        return c;
    }

    /** Name, a horizontal bar in proportion to the largest, and the time. */
    private static JComponent barRow(String name, long seconds, long max, boolean highlight) {
        JPanel row = Ui.transparent(new BorderLayout(12, 0));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
        JLabel n = Ui.label(name, highlight ? Theme.semiBold(13f) : Theme.regular(13f), Theme.INK);
        n.setPreferredSize(new Dimension(180, 20));
        n.setToolTipText(name);
        JLabel time = Ui.label(Fmt.duration(seconds), Theme.semiBold(13f), Theme.INK);
        time.setPreferredSize(new Dimension(90, 20));
        time.setHorizontalAlignment(JLabel.RIGHT);
        JComponent bar = new JComponent() {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Theme.antialias(g);
                int h = 10;
                int y = (getHeight() - h) / 2;
                g.setColor(Theme.WHITE_1);
                g.fillRoundRect(0, y, getWidth(), h, h, h);
                int w = max <= 0 ? 0 : (int) Math.max(4, Math.round(getWidth() * (double) seconds / max));
                g.setColor(Theme.BLUE_500);
                g.fillRoundRect(0, y, w, h, h, h);
                g.dispose();
            }
        };
        row.add(n, BorderLayout.WEST);
        row.add(bar, BorderLayout.CENTER);
        row.add(time, BorderLayout.EAST);
        row.getAccessibleContext().setAccessibleName(name + " " + Fmt.duration(seconds));
        return row;
    }
}

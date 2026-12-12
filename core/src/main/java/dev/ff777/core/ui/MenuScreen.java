package dev.ff777.core.ui;

import dev.ff777.core.FF777Core;
import dev.ff777.core.module.Category;
import dev.ff777.core.module.InfoProvider;
import dev.ff777.core.module.Module;
import dev.ff777.core.render.Canvas;
import dev.ff777.core.render.Theme;
import java.util.ArrayList;
import java.util.List;

/** The FF777 settings menu: category tabs and a grid of module cards with toggle switches. */
public final class MenuScreen extends UiScreen {
	private static final int HEADER = 30;
	private static final int TABS = 20;
	private static final int FOOTER = 32;
	private static final int MARGIN = 12;
	private static final int CARD_HEIGHT = 34;
	private static final int CARD_GAP = 6;

	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private Category tab; // null = all
	private float scroll;
	private final List<UiButton> buttons = new ArrayList<UiButton>();

	public MenuScreen(FF777Core core) {
		super(core);
	}

	@Override
	protected void layout() {
		panelW = Math.min(400, width - 20);
		panelH = Math.min(280, height - 20);
		panelX = (width - panelW) / 2;
		panelY = (height - panelH) / 2;

		buttons.clear();
		int by = panelY + panelH - FOOTER + 7;
		int bw = 90;
		buttons.add(new UiButton(core.lang().t("menu.editHud"), UiButton.Style.ACCENT, new Runnable() {
			@Override
			public void run() {
				core.host().open(new HudEditorScreen(core));
			}
		}).bounds(panelX + MARGIN, by, bw, 18));
		buttons.add(new UiButton(core.lang().t("menu.done"), UiButton.Style.PRIMARY, new Runnable() {
			@Override
			public void run() {
				core.host().close();
			}
		}).bounds(panelX + panelW - MARGIN - bw, by, bw, 18));
		clampScroll();
	}

	private List<Module> visibleModules() {
		List<Module> out = new ArrayList<Module>();
		for (Module module : core.modules().all()) {
			if (tab == null || module.category() == tab) {
				out.add(module);
			}
		}
		return out;
	}

	private int listTop() {
		return panelY + HEADER + TABS + 6;
	}

	private int listBottom() {
		return panelY + panelH - FOOTER;
	}

	private int cardWidth() {
		return (panelW - MARGIN * 2 - CARD_GAP) / 2;
	}

	private int contentHeight() {
		int rows = (visibleModules().size() + 1) / 2;
		return rows * CARD_HEIGHT + Math.max(0, rows - 1) * CARD_GAP;
	}

	private void clampScroll() {
		int max = Math.max(0, contentHeight() - (listBottom() - listTop()));
		scroll = Math.max(0, Math.min(max, scroll));
	}

	private int cardX(int index) {
		return panelX + MARGIN + (index % 2) * (cardWidth() + CARD_GAP);
	}

	private int cardY(int index) {
		return listTop() + (index / 2) * (CARD_HEIGHT + CARD_GAP) - Math.round(scroll);
	}

	private Category[] tabs() {
		return new Category[] {null, Category.HUD, Category.PVP, Category.UTILITY};
	}

	private String tabLabel(Category category) {
		if (category == null) {
			return core.lang().t("menu.tab.all");
		}
		return core.lang().t("menu.tab." + category.name().toLowerCase());
	}

	@Override
	public void render(Canvas canvas, int mx, int my, float partialTick) {
		measureTabs(canvas);
		// Panel and header
		canvas.rect(panelX - 1, panelY - 1, panelW + 2, panelH + 2, Theme.withAlpha(Theme.BLUE_900, 0x55));
		canvas.rect(panelX, panelY, panelW, panelH, Theme.WHITE);
		canvas.rect(panelX, panelY, panelW, HEADER, Theme.BLUE_900);
		canvas.rect(panelX, panelY + HEADER, panelW, 1, Theme.GOLD_500);
		int titleY = panelY + (HEADER - canvas.lineHeight()) / 2 + 1;
		int tx = panelX + MARGIN;
		canvas.text("FF", tx, titleY, Theme.WHITE, false);
		tx += canvas.textWidth("FF");
		canvas.text("777", tx, titleY, Theme.GOLD_500, false);
		tx += canvas.textWidth("777 ");
		canvas.text(core.lang().t("menu.subtitle"), tx, titleY, Theme.BLUE_300, false);
		String version = "v" + core.version();
		canvas.text(version, panelX + panelW - MARGIN - canvas.textWidth(version), titleY, Theme.BLUE_300, false);

		// Tabs
		int tabX = panelX + MARGIN;
		int tabY = panelY + HEADER + 7;
		for (Category category : tabs()) {
			String label = tabLabel(category);
			int w = canvas.textWidth(label);
			boolean selected = category == tab;
			boolean hover = mx >= tabX - 2 && mx < tabX + w + 2 && my >= tabY - 3 && my < tabY + 12;
			canvas.text(label, tabX, tabY, selected ? Theme.BLUE_500 : (hover ? Theme.INK : Theme.INK_MUTED), false);
			if (selected) {
				canvas.rect(tabX, tabY + canvas.lineHeight() + 1, w, 2, Theme.BLUE_500);
			}
			tabX += w + 14;
		}
		canvas.rect(panelX + MARGIN, panelY + HEADER + TABS + 1, panelW - MARGIN * 2, 1, Theme.LINE);

		// Module cards (clipped to the list area)
		int top = listTop();
		int bottom = listBottom();
		canvas.enableClip(panelX, top, panelX + panelW, bottom);
		List<Module> modules = visibleModules();
		boolean mouseInList = my >= top && my < bottom;
		for (int i = 0; i < modules.size(); i++) {
			int x = cardX(i);
			int y = cardY(i);
			if (y + CARD_HEIGHT < top || y > bottom) {
				continue;
			}
			Module module = modules.get(i);
			boolean hover = mouseInList && mx >= x && mx < x + cardWidth() && my >= y && my < y + CARD_HEIGHT;
			card(canvas, module, x, y, cardWidth(), hover, mx, my);
		}
		canvas.disableClip();

		// Scrollbar
		int content = contentHeight();
		int view = bottom - top;
		if (content > view) {
			int barH = Math.max(12, view * view / content);
			int barY = top + Math.round((view - barH) * (scroll / (content - view)));
			canvas.rect(panelX + panelW - 5, barY, 2, barH, Theme.BLUE_300);
		}

		// Footer
		canvas.rect(panelX, bottom, panelW, 1, Theme.LINE);
		for (UiButton button : buttons) {
			button.render(canvas, mx, my);
		}
	}

	static boolean hasSettings(Module module) {
		return !module.settings().isEmpty() || module instanceof InfoProvider || module instanceof dev.ff777.core.module.HasScreen;
	}

	/** Hit box of the settings icon on a card: {x, y, w, h}. */
	private int[] gearBox(int x, int y, int w) {
		return new int[] {x + w - 8 - 22 - 18, y + (CARD_HEIGHT - 14) / 2, 14, 14};
	}

	private void card(Canvas canvas, Module module, int x, int y, int w, boolean hover, int mx, int my) {
		canvas.rect(x, y, w, CARD_HEIGHT, Theme.WHITE_1);
		canvas.outline(x, y, w, CARD_HEIGHT, hover ? Theme.BLUE_300 : Theme.LINE);
		if (module.isActive()) {
			canvas.rect(x, y, 2, CARD_HEIGHT, Theme.GOLD_500);
		} else if (module.isSuspended() && module.isEnabled()) {
			canvas.rect(x, y, 2, CARD_HEIGHT, Theme.INK_MUTED);
		}
		boolean gear = hasSettings(module);
		int textMax = w - 8 - 8 - 26 - (gear ? 18 : 0);
		canvas.text(canvas.fit(core.lang().t(module.nameKey()), textMax), x + 8, y + 7, Theme.INK, false);
		if (module.isSuspended()) {
			canvas.text(canvas.fit(core.lang().t("menu.suspended"), textMax), x + 8, y + 19, Theme.DANGER, false);
		} else {
			canvas.text(canvas.fit(core.lang().t(module.descriptionKey()), textMax), x + 8, y + 19, Theme.INK_MUTED, false);
		}
		if (gear) {
			int[] g = gearBox(x, y, w);
			boolean gearHover = mx >= g[0] && mx < g[0] + g[2] && my >= g[1] && my < g[1] + g[3];
			settingsIcon(canvas, g[0], g[1], gearHover ? Theme.BLUE_500 : Theme.INK_MUTED, gearHover);
		}
		toggle(canvas, x + w - 8 - 22, y + (CARD_HEIGHT - 12) / 2, module.isEnabled());
	}

	/** Three slider lines: the "settings" icon, drawn with fills so it looks the same on every version. */
	private static void settingsIcon(Canvas canvas, int x, int y, int color, boolean hover) {
		if (hover) {
			canvas.rect(x, y, 14, 14, Theme.withAlpha(Theme.BLUE_300, 0x40));
		}
		int[] knobs = {8, 4, 9};
		for (int i = 0; i < 3; i++) {
			int ly = y + 3 + i * 4;
			canvas.rect(x + 2, ly, 10, 1, color);
			canvas.rect(x + knobs[i] - 1, ly - 1, 3, 3, color);
		}
	}

	static void toggle(Canvas canvas, int x, int y, boolean on) {
		canvas.rect(x, y, 22, 12, on ? Theme.BLUE_500 : Theme.LINE);
		canvas.rect(on ? x + 11 : x + 1, y + 1, 10, 10, Theme.WHITE);
		if (!on) {
			canvas.outline(x, y, 22, 12, Theme.withAlpha(Theme.INK_MUTED, 0x66));
		}
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (button == 1) {
			// Right-click a card: open its settings.
			Module module = cardAt(mx, my);
			if (module != null && hasSettings(module)) {
				core.host().open(new ModuleSettingsScreen(core, module, this));
				return true;
			}
			return false;
		}
		if (button != 0) {
			return false;
		}
		for (UiButton b : buttons) {
			if (b.click(mx, my)) {
				return true;
			}
		}
		// Tabs: text widths come from the canvas, so use the hit boxes measured in the last render.
		for (int i = 0; i < tabHits.length; i++) {
			int[] hit = tabHits[i];
			if (hit != null && mx >= hit[0] && mx < hit[1] && my >= hit[2] && my < hit[3]) {
				tab = tabs()[i];
				scroll = 0;
				clampScroll();
				return true;
			}
		}
		if (my >= listTop() && my < listBottom()) {
			List<Module> modules = visibleModules();
			for (int i = 0; i < modules.size(); i++) {
				int x = cardX(i);
				int y = cardY(i);
				if (mx >= x && mx < x + cardWidth() && my >= y && my < y + CARD_HEIGHT) {
					Module module = modules.get(i);
					int[] g = gearBox(x, y, cardWidth());
					if (hasSettings(module) && mx >= g[0] - 2 && mx < g[0] + g[2] + 2 && my >= g[1] - 2 && my < g[1] + g[3] + 2) {
						core.host().open(new ModuleSettingsScreen(core, module, this));
					} else {
						module.toggle();
						core.saveConfig();
					}
					return true;
				}
			}
		}
		return false;
	}

	private Module cardAt(double mx, double my) {
		if (my < listTop() || my >= listBottom()) {
			return null;
		}
		List<Module> modules = visibleModules();
		for (int i = 0; i < modules.size(); i++) {
			int x = cardX(i);
			int y = cardY(i);
			if (mx >= x && mx < x + cardWidth() && my >= y && my < y + CARD_HEIGHT) {
				return modules.get(i);
			}
		}
		return null;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double amount) {
		scroll -= (float) amount * 16f;
		clampScroll();
		return true;
	}

	// Tab hit boxes measured during the last render: {x1, x2, y1, y2}.
	private final int[][] tabHits = new int[4][];

	@Override
	public void onClose() {
		core.saveConfig();
	}

	private void measureTabs(Canvas canvas) {
		int tabX = panelX + MARGIN;
		int tabY = panelY + HEADER + 7;
		Category[] all = tabs();
		for (int i = 0; i < all.length; i++) {
			int w = canvas.textWidth(tabLabel(all[i]));
			tabHits[i] = new int[] {tabX - 3, tabX + w + 3, tabY - 4, tabY + 13};
			tabX += w + 14;
		}
	}
}

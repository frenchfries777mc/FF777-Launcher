package dev.ff777.core.ui;

import dev.ff777.core.FF777Core;
import dev.ff777.core.render.Canvas;
import dev.ff777.core.render.Theme;
import com.google.gson.JsonObject;
import dev.ff777.core.widget.HudContext;
import dev.ff777.core.widget.HudLayout;
import dev.ff777.core.widget.HudProfiles;
import dev.ff777.core.widget.HudShareCode;
import dev.ff777.core.widget.HudWidget;
import dev.ff777.core.widget.SnapGuides;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Drag-and-drop layout editor for the HUD.
 * <ul>
 * <li>Dragging a widget leaves every other widget where it is (they are pinned at the moment the drag starts).</li>
 * <li>Widgets snap to the screen edges and center lines and to the other widgets, with gold guide lines.</li>
 * <li>Hovering shows the widget's name; overlapping widgets get a red outline.</li>
 * <li>The mouse wheel over a widget makes it bigger or smaller (50% to 200%).</li>
 * <li>Right-click a widget for its settings, to hide it or to give it its normal size; the widget list turns any
 * HUD widget on or off.</li>
 * <li>Click a widget to select it; the arrow keys then move it by one pixel (ten with Shift) and Delete hides it.</li>
 * <li>Right-click also sets which edge stays put when the widget's text gets longer (alignment).</li>
 * <li>Layout profiles keep several arrangements (PvP, building, ...) to switch between.</li>
 * <li>Undo (or Ctrl+Z) steps back through moves, size changes, hides and resets made in the editor.</li>
 * </ul>
 */
public final class HudEditorScreen extends UiScreen {
	private static final int SNAP = 4;
	private static final int TOOLBAR_H = 24;
	private static final int BUTTON_W = 52;
	private static final int HISTORY = 50;
	private static final int PANEL_W = 150;
	private static final int PANEL_HEADER = 20;
	private static final int ROW_H = 16;
	private static final int MENU_W = 110;
	private static final int PROFILE_W = 84;
	private static final int MENU_ROW = 16;
	/** Wheel notches on the same widget within this time are one undo step. */
	private static final long SCALE_UNDO_NANOS = 1500000000L;

	/** Bounds measured in the last frame: {x, y, w, h}. Mouse events have no canvas, so we keep these. */
	private final Map<HudWidget, int[]> bounds = new IdentityHashMap<HudWidget, int[]>();
	private final List<UiButton> buttons = new ArrayList<UiButton>();
	private final Deque<Snapshot> history = new ArrayDeque<Snapshot>();

	private HudWidget dragging;
	private boolean dragMoved;
	private int grabX;
	private int grabY;
	private SnapGuides.Result guides;

	private int toolbarX;
	private int toolbarY;
	private int toolbarW;
	private UiButton undoButton;

	private boolean panelOpen;
	private int panelX;
	private int panelY;
	private int panelH;
	private int panelScroll;

	private boolean menuOpen;
	private HudWidget menuWidget;
	private int menuX;
	private int menuY;
	private final List<String> menuLabels = new ArrayList<String>();
	private final List<Runnable> menuActions = new ArrayList<Runnable>();

	private HudWidget lastScaled;
	private long lastScaledNanos;
	private HudWidget selected;
	private HudWidget lastNudged;
	private long lastNudgedNanos;
	private UiButton profileButton;
	private String flashText;
	private long flashUntil;

	/** A widget just turned on while others are pinned: placed in the middle of the screen once its size is known. */
	private HudWidget placeInMiddle;

	public HudEditorScreen(FF777Core core) {
		super(core);
	}

	@Override
	protected void layout() {
		core.setEditorOpen(true);
		buttons.clear();
		toolbarW = Math.min(width - 16, 470);
		toolbarX = (width - toolbarW) / 2;
		toolbarY = height - TOOLBAR_H - 8;
		int y = toolbarY + 4;
		int x = toolbarX + toolbarW - 4 - BUTTON_W;
		buttons.add(new UiButton(core.lang().t("editor.done"), UiButton.Style.PRIMARY, new Runnable() {
			@Override
			public void run() {
				core.host().open(new MenuScreen(core));
			}
		}).bounds(x, y, BUTTON_W, 16));
		x -= BUTTON_W + 4;
		buttons.add(new UiButton(core.lang().t("editor.reset"), UiButton.Style.GHOST, new Runnable() {
			@Override
			public void run() {
				remember();
				for (HudWidget widget : core.modules().widgets()) {
					widget.resetPosition();
					widget.setScale(1f);
				}
				core.saveConfig();
			}
		}).bounds(x, y, BUTTON_W, 16));
		x -= BUTTON_W + 4;
		undoButton = new UiButton(core.lang().t("editor.undo"), UiButton.Style.GHOST, new Runnable() {
			@Override
			public void run() {
				undo();
			}
		}).bounds(x, y, BUTTON_W, 16);
		buttons.add(undoButton);
		x -= BUTTON_W + 4;
		buttons.add(new UiButton(core.lang().t("editor.widgets"), UiButton.Style.ACCENT, new Runnable() {
			@Override
			public void run() {
				panelOpen = !panelOpen;
			}
		}).bounds(x, y, BUTTON_W, 16));
		x -= PROFILE_W + 4;
		profileButton = new UiButton(profileLabel(), UiButton.Style.GHOST, new Runnable() {
			@Override
			public void run() {
				openProfileMenu();
			}
		}).bounds(x, y, PROFILE_W, 16);
		buttons.add(profileButton);

		panelX = width - PANEL_W - 8;
		panelY = 8;
		panelH = Math.min(PANEL_HEADER + core.modules().widgets().size() * ROW_H + 4, toolbarY - 8 - panelY);
		panelScroll = clampScroll(panelScroll);
	}

	@Override
	public boolean blurBackground() {
		return false;
	}

	@Override
	public void render(Canvas canvas, int mx, int my, float partialTick) {
		canvas.rect(0, 0, width, height, Theme.withAlpha(Theme.BLUE_900, 0x30));

		HudContext ctx = core.hudContext(true);
		bounds.clear();
		bounds.putAll(HudLayout.compute(core.modules().widgets(), canvas, ctx, width, height));
		if (placeInMiddle != null) {
			int[] b = bounds.get(placeInMiddle);
			if (b != null) {
				placeInMiddle.moveTo((width - b[2]) / 2, (height - b[3]) / 2, width, height, b[2], b[3]);
				b[0] = placeInMiddle.x(width, b[2]);
				b[1] = placeInMiddle.y(height, b[3]);
				core.saveConfig();
			}
			placeInMiddle = null;
		}

		if (dragging != null && guides != null) {
			if (guides.guideX >= 0) {
				canvas.rect(guides.guideX, 0, 1, height, Theme.GOLD_300);
			}
			if (guides.guideY >= 0) {
				canvas.rect(0, guides.guideY, width, 1, Theme.GOLD_300);
			}
		}

		boolean overUi = menuOpen || inPanel(mx, my) || (dragging == null && inToolbar(mx, my));
		HudWidget hovered = dragging == null && !overUi ? widgetAt(mx, my) : null;
		for (HudWidget widget : core.modules().widgets()) {
			int[] b = bounds.get(widget);
			if (b == null) {
				continue;
			}
			widget.renderAt(canvas, ctx, b[0], b[1]);
			int border;
			if (widget == dragging) {
				border = overlapsAny(widget) ? Theme.DANGER : Theme.GOLD_500;
			} else if (widget == hovered || widget == menuWidget) {
				border = Theme.BLUE_300;
			} else if (widget == selected) {
				border = Theme.GOLD_300;
			} else {
				border = Theme.withAlpha(Theme.WHITE, 0x70);
			}
			canvas.outline(b[0] - 1, b[1] - 1, b[2] + 2, b[3] + 2, border);
		}

		HudWidget named = dragging != null ? dragging : hovered != null ? hovered : menuWidget != null ? menuWidget : selected;
		if (named != null && bounds.containsKey(named)) {
			nameTag(canvas, named, bounds.get(named));
		}

		if (dragging == null) {
			renderToolbar(canvas, mx, my);
			if (panelOpen) {
				renderPanel(canvas, mx, my);
			}
		}
		if (menuOpen) {
			renderMenu(canvas, mx, my);
		}
	}

	private String profileLabel() {
		return core.lang().t("editor.profile", core.lang().t("editor.profile." + core.profiles().active()));
	}

	private void openProfileMenu() {
		menuLabels.clear();
		menuActions.clear();
		for (final String slot : HudProfiles.SLOTS) {
			String name = core.lang().t("editor.profile." + slot);
			menuLabels.add((slot.equals(core.profiles().active()) ? "\u00BB " : "   ") + name);
			menuActions.add(new Runnable() {
				@Override
				public void run() {
					if (!slot.equals(core.profiles().active())) {
						// Undo works inside one profile; switching is its own step back (switch again).
						history.clear();
						selected = null;
						core.switchProfile(slot);
						profileButton.label = profileLabel();
					}
				}
			});
		}
		menuLabels.add("   " + core.lang().t("editor.share.copy"));
		menuActions.add(new Runnable() {
			@Override
			public void run() {
				core.game().setClipboard(HudShareCode.encode(core.modules().widgets()));
				flash(core.lang().t("editor.share.copied"));
			}
		});
		menuLabels.add("   " + core.lang().t("editor.share.paste"));
		menuActions.add(new Runnable() {
			@Override
			public void run() {
				Snapshot before = new Snapshot(core.modules().widgets());
				try {
					int n = HudShareCode.apply(core.game().getClipboard(), core.modules().widgets());
					history.push(before);
					selected = null;
					core.saveConfig();
					flash(core.lang().t("editor.share.pasted", n));
				} catch (IllegalArgumentException e) {
					flash(core.lang().t("editor.share.invalid"));
				}
			}
		});
		int h = menuLabels.size() * MENU_ROW + 4;
		menuWidget = null;
		menuOpen = true;
		menuX = Math.max(0, Math.min(width - MENU_W, profileButton.x));
		menuY = Math.max(0, profileButton.y - h - 2);
	}

	private void nameTag(Canvas canvas, HudWidget widget, int[] b) {
		String name = core.lang().t(widget.nameKey());
		if (widget.scale() != 1f) {
			name = name + " \u00B7 " + Math.round(widget.scale() * 100f) + "%";
		}
		int w = canvas.textWidth(name) + 6;
		int h = canvas.lineHeight() + 3;
		int x = Math.max(0, Math.min(width - w, b[0] - 1));
		int y = b[1] - 1 - h >= 0 ? b[1] - 1 - h : Math.min(height - h, b[1] + b[3] + 1);
		canvas.rect(x, y, w, h, Theme.BLUE_900);
		canvas.text(name, x + 3, y + 2, Theme.WHITE, false);
	}

	private void flash(String text) {
		flashText = text;
		flashUntil = System.nanoTime() + 3_000_000_000L;
	}

	private void renderToolbar(Canvas canvas, int mx, int my) {
		if (flashText != null && System.nanoTime() < flashUntil) {
			int fw = canvas.textWidth(flashText) + 12;
			int fx = (width - fw) / 2;
			int fy = toolbarY - 20;
			canvas.rect(fx, fy, fw, 16, Theme.BLUE_900);
			canvas.centeredText(flashText, width / 2, fy + 4, Theme.WHITE, false);
		}
		canvas.rect(toolbarX, toolbarY, toolbarW, TOOLBAR_H, Theme.WHITE);
		canvas.outline(toolbarX, toolbarY, toolbarW, TOOLBAR_H, Theme.LINE);
		canvas.rect(toolbarX, toolbarY, 2, TOOLBAR_H, Theme.GOLD_500);
		int hintMax = profileButton.x - toolbarX - 12;
		if (hintMax > 24) {
			canvas.text(canvas.fit(core.lang().t("editor.hint"), hintMax), toolbarX + 8,
				toolbarY + (TOOLBAR_H - canvas.lineHeight()) / 2 + 1, Theme.INK_MUTED, false);
		}
		for (UiButton button : buttons) {
			button.render(canvas, mx, my);
		}
		if (history.isEmpty()) {
			// No undo yet: grey the button out.
			canvas.rect(undoButton.x, undoButton.y, undoButton.width, undoButton.height, Theme.withAlpha(Theme.WHITE, 0x99));
		}
	}

	private void renderPanel(Canvas canvas, int mx, int my) {
		canvas.rect(panelX, panelY, PANEL_W, panelH, Theme.WHITE);
		canvas.outline(panelX, panelY, PANEL_W, panelH, Theme.LINE);
		canvas.rect(panelX, panelY, PANEL_W, 2, Theme.GOLD_500);
		canvas.text(canvas.fit(core.lang().t("editor.panel.title"), PANEL_W - 12), panelX + 6, panelY + 7, Theme.INK, false);

		List<HudWidget> widgets = core.modules().widgets();
		int top = panelY + PANEL_HEADER;
		int bottom = panelY + panelH - 2;
		canvas.enableClip(panelX + 1, top, panelX + PANEL_W - 1, bottom);
		for (int i = 0; i < widgets.size(); i++) {
			HudWidget widget = widgets.get(i);
			int ry = top + i * ROW_H - panelScroll;
			if (ry + ROW_H < top || ry > bottom) {
				continue;
			}
			boolean hover = mx >= panelX && mx < panelX + PANEL_W && my >= Math.max(ry, top) && my < Math.min(ry + ROW_H, bottom);
			if (hover) {
				canvas.rect(panelX + 1, ry, PANEL_W - 2, ROW_H, Theme.WHITE_1);
			}
			int textColor = widget.isEnabled() ? Theme.INK : Theme.INK_MUTED;
			canvas.text(canvas.fit(core.lang().t(widget.nameKey()), PANEL_W - 12 - 26), panelX + 6, ry + (ROW_H - canvas.lineHeight()) / 2 + 1, textColor, false);
			MenuScreen.toggle(canvas, panelX + PANEL_W - 6 - 22, ry + 2, widget.isEnabled());
		}
		canvas.disableClip();
		int content = widgets.size() * ROW_H;
		int view = bottom - top;
		if (content > view && view > 0) {
			int barH = Math.max(12, view * view / content);
			int barY = top + (view - barH) * panelScroll / Math.max(1, content - view);
			canvas.rect(panelX + PANEL_W - 3, barY, 2, barH, Theme.BLUE_300);
		}
	}

	private void renderMenu(Canvas canvas, int mx, int my) {
		int h = menuLabels.size() * MENU_ROW + 4;
		canvas.rect(menuX, menuY, MENU_W, h, Theme.WHITE);
		canvas.outline(menuX, menuY, MENU_W, h, Theme.LINE);
		for (int i = 0; i < menuLabels.size(); i++) {
			int ry = menuY + 2 + i * MENU_ROW;
			boolean hover = mx >= menuX && mx < menuX + MENU_W && my >= ry && my < ry + MENU_ROW;
			if (hover) {
				canvas.rect(menuX + 1, ry, MENU_W - 2, MENU_ROW, Theme.WHITE_1);
			}
			canvas.text(canvas.fit(menuLabels.get(i), MENU_W - 12), menuX + 6, ry + (MENU_ROW - canvas.lineHeight()) / 2 + 1, Theme.INK, false);
		}
	}

	private HudWidget widgetAt(double mx, double my) {
		List<HudWidget> widgets = core.modules().widgets();
		for (int i = widgets.size() - 1; i >= 0; i--) {
			int[] b = bounds.get(widgets.get(i));
			if (b != null && mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3]) {
				return widgets.get(i);
			}
		}
		return null;
	}

	private boolean overlapsAny(HudWidget widget) {
		int[] a = bounds.get(widget);
		for (Map.Entry<HudWidget, int[]> e : bounds.entrySet()) {
			int[] b = e.getValue();
			if (e.getKey() != widget && a[0] < b[0] + b[2] && b[0] < a[0] + a[2] && a[1] < b[1] + b[3] && b[1] < a[1] + a[3]) {
				return true;
			}
		}
		return false;
	}

	private boolean inToolbar(double mx, double my) {
		return mx >= toolbarX && mx < toolbarX + toolbarW && my >= toolbarY && my < toolbarY + TOOLBAR_H;
	}

	private boolean inPanel(double mx, double my) {
		return panelOpen && mx >= panelX && mx < panelX + PANEL_W && my >= panelY && my < panelY + panelH;
	}

	private int clampScroll(int scroll) {
		int view = panelH - PANEL_HEADER - 2;
		int max = Math.max(0, core.modules().widgets().size() * ROW_H - view);
		return Math.max(0, Math.min(max, scroll));
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		lastScaled = null;
		lastNudged = null;
		if (menuOpen) {
			// Any click closes the menu; a left click on an entry also runs it.
			int index = (int) Math.floor((my - menuY - 2) / MENU_ROW);
			boolean inside = mx >= menuX && mx < menuX + MENU_W && index >= 0 && index < menuActions.size();
			Runnable action = inside && button == 0 ? menuActions.get(index) : null;
			menuWidget = null;
			menuOpen = false;
			if (action != null) {
				action.run();
			}
			return true;
		}
		if (button == 0) {
			for (UiButton b : buttons) {
				if (b.click(mx, my)) {
					return true;
				}
			}
		}
		if (inToolbar(mx, my)) {
			return true;
		}
		if (inPanel(mx, my)) {
			int index = (int) Math.floor((my - panelY - PANEL_HEADER + panelScroll) / ROW_H);
			List<HudWidget> widgets = core.modules().widgets();
			if (button == 0 && my >= panelY + PANEL_HEADER && index >= 0 && index < widgets.size()) {
				toggleFromEditor(widgets.get(index));
			}
			return true;
		}
		HudWidget widget = widgetAt(mx, my);
		if (widget == null) {
			if (button == 0) {
				selected = null;
			}
			return false;
		}
		selected = widget;
		if (button == 1) {
			openMenu(widget, mx, my);
			return true;
		}
		if (button == 0) {
			int[] b = bounds.get(widget);
			dragging = widget;
			dragMoved = false;
			grabX = (int) Math.round(mx) - b[0];
			grabY = (int) Math.round(my) - b[1];
			return true;
		}
		return false;
	}

	private void openMenu(final HudWidget widget, double mx, double my) {
		menuLabels.clear();
		menuActions.clear();
		if (MenuScreen.hasSettings(widget)) {
			menuLabels.add(core.lang().t("editor.menu.settings"));
			menuActions.add(new Runnable() {
				@Override
				public void run() {
					core.host().open(new ModuleSettingsScreen(core, widget, HudEditorScreen.this));
				}
			});
		}
		if (widget.scale() != 1f) {
			menuLabels.add(core.lang().t("editor.menu.normalSize"));
			menuActions.add(new Runnable() {
				@Override
				public void run() {
					remember();
					widget.setScale(1f);
					core.saveConfig();
				}
			});
		}
		menuLabels.add(core.lang().t("editor.menu.align", core.lang().t("editor.align." + widget.align().name().toLowerCase(java.util.Locale.ROOT))));
		menuActions.add(new Runnable() {
			@Override
			public void run() {
				remember();
				pin(widget);
				widget.setAlign(widget.align().next());
				core.saveConfig();
			}
		});
		menuLabels.add(core.lang().t("editor.menu.hide"));
		menuActions.add(new Runnable() {
			@Override
			public void run() {
				remember();
				widget.setEnabled(false);
				core.saveConfig();
			}
		});
		int h = menuLabels.size() * MENU_ROW + 4;
		menuWidget = widget;
		menuOpen = true;
		menuX = Math.max(0, Math.min(width - MENU_W, (int) mx));
		menuY = Math.max(0, Math.min(height - h, (int) my));
	}

	private void toggleFromEditor(HudWidget widget) {
		remember();
		boolean turningOn = !widget.isEnabled();
		widget.toggle();
		if (turningOn && !widget.hasCustomPosition() && anyPinned()) {
			// The automatic stacks only know about other automatic widgets; with pinned widgets around, a newly
			// shown widget would land on top of one. Put it in the middle for the player to drag into place.
			placeInMiddle = widget;
		}
		core.saveConfig();
	}

	private boolean anyPinned() {
		for (HudWidget widget : core.modules().widgets()) {
			if (widget.isActive() && widget.hasCustomPosition()) {
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseDragged(double mx, double my, int button) {
		if (dragging == null) {
			return false;
		}
		int[] b = bounds.get(dragging);
		if (b == null) {
			return true;
		}
		if (!dragMoved) {
			remember();
			pinAll();
			dragMoved = true;
		}
		int w = b[2];
		int h = b[3];
		List<int[]> others = new ArrayList<int[]>();
		for (Map.Entry<HudWidget, int[]> e : bounds.entrySet()) {
			if (e.getKey() != dragging) {
				others.add(e.getValue());
			}
		}
		guides = SnapGuides.snap((int) Math.round(mx) - grabX, (int) Math.round(my) - grabY, w, h, others, width, height, SNAP);
		dragging.moveTo(guides.x, guides.y, width, height, w, h);
		b[0] = dragging.x(width, w);
		b[1] = dragging.y(height, h);
		return true;
	}

	/** Fixes every visible widget where it is now, so moving one does not reshuffle the automatic stacks. */
	private void pin(HudWidget widget) {
		int[] b = bounds.get(widget);
		if (b != null && !widget.hasCustomPosition()) {
			pinAll();
		}
	}

	private void pinAll() {
		for (Map.Entry<HudWidget, int[]> e : bounds.entrySet()) {
			HudWidget widget = e.getKey();
			int[] b = e.getValue();
			if (!widget.hasCustomPosition()) {
				widget.moveTo(b[0], b[1], width, height, b[2], b[3]);
			}
		}
	}

	@Override
	public boolean mouseReleased(double mx, double my, int button) {
		if (dragging != null) {
			dragging = null;
			guides = null;
			if (dragMoved) {
				core.saveConfig();
			}
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double amount) {
		if (inPanel(mx, my)) {
			panelScroll = clampScroll(panelScroll - (int) Math.signum(amount) * ROW_H);
			return true;
		}
		if (dragging != null || menuOpen || amount == 0) {
			return false;
		}
		HudWidget widget = widgetAt(mx, my);
		if (widget == null) {
			return false;
		}
		float before = widget.scale();
		float after = before + (amount > 0 ? HudWidget.SCALE_STEP : -HudWidget.SCALE_STEP);
		long now = System.nanoTime();
		if (widget != lastScaled || now - lastScaledNanos > SCALE_UNDO_NANOS) {
			remember();
		}
		widget.setScale(after);
		lastScaled = widget;
		lastScaledNanos = now;
		if (widget.scale() != before) {
			// The widget keeps its place (relative position), so one against an edge stays against that edge.
			core.saveConfig();
		}
		return true;
	}

	@Override
	public boolean keyPressed(int key, boolean shift, boolean ctrl) {
		if (key == KEY_Z && ctrl) {
			undo();
			return true;
		}
		if (menuOpen || dragging != null || selected == null || !bounds.containsKey(selected)) {
			return false;
		}
		if (key == KEY_DELETE) {
			remember();
			selected.setEnabled(false);
			selected = null;
			core.saveConfig();
			return true;
		}
		int dx = key == KEY_LEFT ? -1 : key == KEY_RIGHT ? 1 : 0;
		int dy = key == KEY_UP ? -1 : key == KEY_DOWN ? 1 : 0;
		if (dx == 0 && dy == 0) {
			return false;
		}
		int step = shift ? 10 : 1;
		long now = System.nanoTime();
		if (selected != lastNudged || now - lastNudgedNanos > SCALE_UNDO_NANOS) {
			remember();
		}
		lastNudged = selected;
		lastNudgedNanos = now;
		pinAll();
		int[] b = bounds.get(selected);
		int nx = Math.max(0, Math.min(width - b[2], b[0] + dx * step));
		int ny = Math.max(0, Math.min(height - b[3], b[1] + dy * step));
		selected.moveTo(nx, ny, width, height, b[2], b[3]);
		b[0] = selected.x(width, b[2]);
		b[1] = selected.y(height, b[3]);
		core.saveConfig();
		return true;
	}

	@Override
	public void onClose() {
		core.setEditorOpen(false);
		core.saveConfig();
	}

	private void remember() {
		history.push(new Snapshot(core.modules().widgets()));
		while (history.size() > HISTORY) {
			history.removeLast();
		}
	}

	private void undo() {
		if (history.isEmpty()) {
			return;
		}
		history.pop().restore();
		core.saveConfig();
	}

	/** Positions, sizes, alignment and on/off state of every HUD widget, for undo. */
	private static final class Snapshot {
		private final List<HudWidget> widgets = new ArrayList<HudWidget>();
		private final List<JsonObject> state = new ArrayList<JsonObject>();

		Snapshot(List<HudWidget> all) {
			for (HudWidget widget : all) {
				widgets.add(widget);
				state.add(widget.saveLayout());
			}
		}

		void restore() {
			for (int i = 0; i < widgets.size(); i++) {
				widgets.get(i).loadLayout(state.get(i));
			}
		}
	}
}

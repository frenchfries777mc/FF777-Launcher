package dev.ff777.core.ui;

import dev.ff777.core.FF777Core;
import dev.ff777.core.render.Canvas;
import dev.ff777.core.render.Theme;
import dev.ff777.core.widget.HudContext;
import dev.ff777.core.widget.HudLayout;
import dev.ff777.core.widget.HudWidget;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Drag-and-drop layout editor for enabled HUD widgets. Snaps to the screen center lines. */
public final class HudEditorScreen extends UiScreen {
	private static final int SNAP = 4;
	private static final int TOOLBAR_H = 24;

	/** Bounds measured in the last frame: {x, y, w, h}. Mouse events have no canvas, so we keep these. */
	private final Map<HudWidget, int[]> bounds = new IdentityHashMap<HudWidget, int[]>();
	private final List<UiButton> buttons = new ArrayList<UiButton>();
	private HudWidget dragging;
	private int grabX;
	private int grabY;
	private boolean snappedX;
	private boolean snappedY;
	private int toolbarX;
	private int toolbarY;
	private int toolbarW;

	public HudEditorScreen(FF777Core core) {
		super(core);
	}

	@Override
	protected void layout() {
		core.setEditorOpen(true);
		buttons.clear();
		toolbarW = Math.min(width - 16, 320);
		toolbarX = (width - toolbarW) / 2;
		toolbarY = height - TOOLBAR_H - 8;
		buttons.add(new UiButton(core.lang().t("editor.reset"), UiButton.Style.GHOST, new Runnable() {
			@Override
			public void run() {
				for (HudWidget widget : core.modules().widgets()) {
					widget.resetPosition();
				}
				core.saveConfig();
			}
		}).bounds(toolbarX + toolbarW - 4 - 56 - 4 - 56, toolbarY + 4, 56, 16));
		buttons.add(new UiButton(core.lang().t("editor.done"), UiButton.Style.PRIMARY, new Runnable() {
			@Override
			public void run() {
				core.host().open(new MenuScreen(core));
			}
		}).bounds(toolbarX + toolbarW - 4 - 56, toolbarY + 4, 56, 16));
	}

	@Override
	public boolean blurBackground() {
		return false;
	}

	@Override
	public void render(Canvas canvas, int mx, int my, float partialTick) {
		canvas.rect(0, 0, width, height, Theme.withAlpha(Theme.BLUE_900, 0x30));
		if (dragging != null) {
			if (snappedX) {
				canvas.rect(width / 2, 0, 1, height, Theme.GOLD_300);
			}
			if (snappedY) {
				canvas.rect(0, height / 2, width, 1, Theme.GOLD_300);
			}
		}

		HudContext ctx = core.hudContext(true);
		bounds.clear();
		bounds.putAll(HudLayout.compute(core.modules().widgets(), canvas, ctx, width, height));
		HudWidget hovered = dragging == null ? widgetAt(mx, my) : null;
		for (HudWidget widget : core.modules().widgets()) {
			int[] b = bounds.get(widget);
			if (b == null) {
				continue;
			}
			widget.render(canvas, ctx, b[0], b[1]);
			int border = widget == dragging ? Theme.GOLD_500 : (widget == hovered ? Theme.BLUE_300 : Theme.withAlpha(Theme.WHITE, 0x70));
			canvas.outline(b[0] - 1, b[1] - 1, b[2] + 2, b[3] + 2, border);
		}

		// Toolbar
		canvas.rect(toolbarX, toolbarY, toolbarW, TOOLBAR_H, Theme.WHITE);
		canvas.outline(toolbarX, toolbarY, toolbarW, TOOLBAR_H, Theme.LINE);
		canvas.rect(toolbarX, toolbarY, 2, TOOLBAR_H, Theme.GOLD_500);
		int hintMax = toolbarW - 8 - (56 + 4) * 2 - 6;
		canvas.text(canvas.fit(core.lang().t("editor.hint"), hintMax), toolbarX + 8, toolbarY + (TOOLBAR_H - canvas.lineHeight()) / 2 + 1, Theme.INK_MUTED, false);
		for (UiButton button : buttons) {
			button.render(canvas, mx, my);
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

	private boolean inToolbar(double mx, double my) {
		return mx >= toolbarX && mx < toolbarX + toolbarW && my >= toolbarY && my < toolbarY + TOOLBAR_H;
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (button != 0) {
			return false;
		}
		for (UiButton b : buttons) {
			if (b.click(mx, my)) {
				return true;
			}
		}
		if (inToolbar(mx, my)) {
			return true;
		}
		HudWidget widget = widgetAt(mx, my);
		if (widget != null) {
			int[] b = bounds.get(widget);
			dragging = widget;
			grabX = (int) Math.round(mx) - b[0];
			grabY = (int) Math.round(my) - b[1];
			return true;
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
		int w = b[2];
		int h = b[3];
		int x = (int) Math.round(mx) - grabX;
		int y = (int) Math.round(my) - grabY;
		snappedX = Math.abs(x + w / 2 - width / 2) <= SNAP;
		snappedY = Math.abs(y + h / 2 - height / 2) <= SNAP;
		if (snappedX) {
			x = width / 2 - w / 2;
		}
		if (snappedY) {
			y = height / 2 - h / 2;
		}
		dragging.moveTo(x, y, width, height, w, h);
		b[0] = dragging.x(width, w);
		b[1] = dragging.y(height, h);
		return true;
	}

	@Override
	public boolean mouseReleased(double mx, double my, int button) {
		if (dragging != null) {
			dragging = null;
			snappedX = false;
			snappedY = false;
			core.saveConfig();
			return true;
		}
		return false;
	}

	@Override
	public void onClose() {
		core.setEditorOpen(false);
		core.saveConfig();
	}
}

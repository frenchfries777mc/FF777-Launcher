package dev.ff777.core.ui;

import dev.ff777.core.FF777Core;
import dev.ff777.core.module.CrosshairModule;
import dev.ff777.core.module.HasScreen;
import dev.ff777.core.module.InfoProvider;
import dev.ff777.core.module.Module;
import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.module.setting.ChoiceSetting;
import dev.ff777.core.module.setting.ColorSetting;
import dev.ff777.core.module.setting.IntSetting;
import dev.ff777.core.module.setting.Setting;
import dev.ff777.core.render.Canvas;
import dev.ff777.core.render.Theme;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Settings of one module: toggles, sliders, choices and color swatches, with a live crosshair preview. */
public final class ModuleSettingsScreen extends UiScreen {
	private static final int HEADER = 30;
	private static final int FOOTER = 32;
	private static final int MARGIN = 12;
	private static final int ROW = 20;
	private static final int SLIDER_W = 90;
	private static final int SWATCH = 9;
	private static final int SWATCH_GAP = 2;
	private static final int PREVIEW_W = 104;
	private static final long PREVIEW_CYCLE_NANOS = 1_500_000_000L;

	private final Module module;
	private final UiScreen parent;
	private final List<UiButton> buttons = new ArrayList<UiButton>();
	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private float scroll;
	private IntSetting dragging;
	private int[] draggingTrack;

	public ModuleSettingsScreen(FF777Core core, Module module, UiScreen parent) {
		super(core);
		this.module = module;
		this.parent = parent;
	}

	private boolean hasPreview() {
		return module instanceof CrosshairModule;
	}

	private List<String> info() {
		return module instanceof InfoProvider ? ((InfoProvider) module).infoLines(core) : Collections.<String>emptyList();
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
		buttons.add(new UiButton(core.lang().t("settings.reset"), UiButton.Style.GHOST, new Runnable() {
			@Override
			public void run() {
				boolean enabled = module.isEnabled();
				for (Setting<?> setting : module.settings()) {
					setting.reset();
				}
				module.setEnabled(enabled);
				core.saveConfig();
			}
		}).bounds(panelX + MARGIN, by, bw, 18));
		buttons.add(new UiButton(core.lang().t("settings.back"), UiButton.Style.PRIMARY, new Runnable() {
			@Override
			public void run() {
				core.saveConfig();
				core.host().open(parent);
			}
		}).bounds(panelX + panelW - MARGIN - bw, by, bw, 18));
		if (module instanceof HasScreen) {
			final HasScreen own = (HasScreen) module;
			final UiScreen self = this;
			buttons.add(new UiButton(core.lang().t(own.screenButtonKey()), UiButton.Style.ACCENT, new Runnable() {
				@Override
				public void run() {
					core.saveConfig();
					core.host().open(own.createScreen(core, self));
				}
			}).bounds(panelX + (panelW - 110) / 2, by, 110, 18));
		}
		clampScroll();
	}

	private List<Setting<?>> visibleSettings() {
		List<Setting<?>> out = new ArrayList<Setting<?>>();
		for (Setting<?> setting : module.settings()) {
			if (setting.visible()) {
				out.add(setting);
			}
		}
		return out;
	}

	private int infoHeight() {
		List<String> lines = info();
		return lines.isEmpty() ? 0 : lines.size() * 11 + 8;
	}

	private int listTop() {
		return panelY + HEADER + 22 + infoHeight();
	}

	private int listBottom() {
		return panelY + panelH - FOOTER - 4;
	}

	private int listLeft() {
		return panelX + MARGIN;
	}

	private int listRight() {
		return panelX + panelW - MARGIN - (hasPreview() ? PREVIEW_W + 8 : 0);
	}

	private void clampScroll() {
		int content = visibleSettings().size() * ROW;
		int max = Math.max(0, content - (listBottom() - listTop()));
		scroll = Math.max(0, Math.min(max, scroll));
	}

	private int rowY(int index) {
		return listTop() + index * ROW - Math.round(scroll);
	}

	private String label(Setting<?> setting) {
		return core.lang().tOr(setting.labelKey(module.id()), setting.fallbackLabelKey());
	}

	private String optionLabel(ChoiceSetting setting, String option) {
		String key = setting.optionKey(module.id(), option);
		return core.lang().tOr(key, "setting.option." + option);
	}

	// ---- Control geometry (shared by render and input) ----

	private int[] toggleBox(int y) {
		return new int[] {listRight() - 22, y + (ROW - 12) / 2, 22, 12};
	}

	private int[] sliderTrack(int y) {
		return new int[] {listRight() - SLIDER_W, y + ROW / 2 - 1, SLIDER_W, 3};
	}

	private int[] choiceBox(int y) {
		return new int[] {listRight() - 96, y + 2, 96, ROW - 4};
	}

	private int swatchX(int index) {
		int total = ColorSetting.PALETTE.length * (SWATCH + SWATCH_GAP) - SWATCH_GAP;
		return listRight() - total + index * (SWATCH + SWATCH_GAP);
	}

	private int[] headerToggle() {
		return new int[] {panelX + panelW - MARGIN - 22, panelY + (HEADER - 12) / 2, 22, 12};
	}

	@Override
	public void render(Canvas canvas, int mx, int my, float partialTick) {
		canvas.rect(panelX - 1, panelY - 1, panelW + 2, panelH + 2, Theme.withAlpha(Theme.BLUE_900, 0x55));
		canvas.rect(panelX, panelY, panelW, panelH, Theme.WHITE);
		canvas.rect(panelX, panelY, panelW, HEADER, Theme.BLUE_900);
		canvas.rect(panelX, panelY + HEADER, panelW, 1, Theme.GOLD_500);
		int titleY = panelY + (HEADER - canvas.lineHeight()) / 2 + 1;
		String title = core.lang().t(module.nameKey());
		canvas.text(title, panelX + MARGIN, titleY, Theme.WHITE, false);
		String state = module.isSuspended() ? core.lang().t("menu.suspended") : core.lang().t(module.isEnabled() ? "menu.on" : "menu.off");
		int[] ht = headerToggle();
		canvas.text(state, ht[0] - 6 - canvas.textWidth(state), titleY, module.isSuspended() ? Theme.GOLD_300 : Theme.BLUE_300, false);
		MenuScreen.toggle(canvas, ht[0], ht[1], module.isEnabled());

		canvas.text(canvas.fit(core.lang().t(module.descriptionKey()), panelW - MARGIN * 2), panelX + MARGIN, panelY + HEADER + 8, Theme.INK_MUTED, false);

		int infoY = panelY + HEADER + 22;
		List<String> lines = info();
		if (!lines.isEmpty()) {
			canvas.rect(listLeft(), infoY - 2, panelW - MARGIN * 2, lines.size() * 11 + 4, Theme.WHITE_1);
			canvas.rect(listLeft(), infoY - 2, 2, lines.size() * 11 + 4, Theme.BLUE_500);
			for (String line : lines) {
				canvas.text(canvas.fit(line, panelW - MARGIN * 2 - 10), listLeft() + 7, infoY, Theme.INK, false);
				infoY += 11;
			}
		}

		int top = listTop();
		int bottom = listBottom();
		List<Setting<?>> settings = visibleSettings();
		if (settings.isEmpty() && lines.isEmpty()) {
			canvas.text(core.lang().t("settings.none"), listLeft(), top + 4, Theme.INK_MUTED, false);
		}
		canvas.enableClip(panelX, top, panelX + panelW, bottom);
		for (int i = 0; i < settings.size(); i++) {
			int y = rowY(i);
			if (y + ROW < top || y > bottom) {
				continue;
			}
			Setting<?> setting = settings.get(i);
			if (i > 0) {
				canvas.rect(listLeft(), y, listRight() - listLeft(), 1, Theme.LINE);
			}
			canvas.text(canvas.fit(label(setting), 120), listLeft(), y + (ROW - canvas.lineHeight()) / 2 + 1, Theme.INK, false);
			control(canvas, setting, y, mx, my);
		}
		canvas.disableClip();

		if (hasPreview()) {
			preview(canvas);
		}
		canvas.rect(panelX, panelY + panelH - FOOTER, panelW, 1, Theme.LINE);
		for (UiButton button : buttons) {
			button.render(canvas, mx, my);
		}
	}

	private void control(Canvas canvas, Setting<?> setting, int y, int mx, int my) {
		int textY = y + (ROW - canvas.lineHeight()) / 2 + 1;
		if (setting instanceof BoolSetting) {
			int[] b = toggleBox(y);
			MenuScreen.toggle(canvas, b[0], b[1], ((BoolSetting) setting).on());
		} else if (setting instanceof IntSetting) {
			IntSetting s = (IntSetting) setting;
			int[] t = sliderTrack(y);
			canvas.rect(t[0], t[1], t[2], t[3], Theme.LINE);
			int knob = t[0] + Math.round(s.fraction() * (t[2] - 1));
			canvas.rect(t[0], t[1], knob - t[0] + 1, t[3], Theme.BLUE_500);
			boolean hot = dragging == s || (mx >= t[0] - 3 && mx < t[0] + t[2] + 3 && my >= y && my < y + ROW);
			canvas.rect(knob - 2, t[1] - 4, 5, 11, hot ? Theme.BLUE_700 : Theme.BLUE_500);
			String value = s.display();
			canvas.text(value, t[0] - 8 - canvas.textWidth(value), textY, Theme.INK, false);
		} else if (setting instanceof ChoiceSetting) {
			ChoiceSetting s = (ChoiceSetting) setting;
			int[] b = choiceBox(y);
			boolean hover = mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3];
			canvas.rect(b[0], b[1], b[2], b[3], hover ? Theme.WHITE_1 : Theme.WHITE);
			canvas.outline(b[0], b[1], b[2], b[3], hover ? Theme.BLUE_300 : Theme.LINE);
			canvas.text("<", b[0] + 5, textY, Theme.BLUE_500, false);
			canvas.text(">", b[0] + b[2] - 5 - canvas.textWidth(">"), textY, Theme.BLUE_500, false);
			canvas.centeredText(canvas.fit(optionLabel(s, s.get()), b[2] - 24), b[0] + b[2] / 2, textY, Theme.INK, false);
		} else if (setting instanceof ColorSetting) {
			ColorSetting s = (ColorSetting) setting;
			int sy = y + (ROW - SWATCH) / 2;
			for (int i = 0; i < ColorSetting.PALETTE.length; i++) {
				int x = swatchX(i);
				int color = ColorSetting.PALETTE[i];
				boolean selected = (color & 0xFFFFFF) == (s.argb() & 0xFFFFFF);
				canvas.rect(x - 1, sy - 1, SWATCH + 2, SWATCH + 2, selected ? Theme.BLUE_500 : Theme.LINE);
				canvas.rect(x, sy, SWATCH, SWATCH, color);
				if (selected) {
					canvas.rect(x - 2, sy + SWATCH + 2, SWATCH + 4, 1, Theme.BLUE_500);
				}
			}
		}
	}

	private void preview(Canvas canvas) {
		int x = panelX + panelW - MARGIN - PREVIEW_W;
		int y = listTop();
		int h = Math.min(90, listBottom() - y);
		// A sky-and-grass scene so both light and dark crosshairs can be judged.
		canvas.rect(x, y, PREVIEW_W, h * 3 / 5, 0xFF7BA4E8);
		canvas.rect(x, y + h * 3 / 5, PREVIEW_W, h - h * 3 / 5, 0xFF5E8C3A);
		canvas.outline(x, y, PREVIEW_W, h, Theme.LINE);
		CrosshairModule crosshair = (CrosshairModule) module;
		long phase = System.nanoTime() % PREVIEW_CYCLE_NANOS;
		int color = crosshair.currentColor(phase);
		crosshair.render(canvas, x + PREVIEW_W / 2, y + h / 2, color);
		canvas.centeredText(core.lang().t("settings.preview"), x + PREVIEW_W / 2, y + h + 4, Theme.INK_MUTED, false);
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
		int[] ht = headerToggle();
		if (inside(mx, my, ht[0] - 2, ht[1] - 2, ht[2] + 4, ht[3] + 4)) {
			module.toggle();
			core.saveConfig();
			return true;
		}
		if (my < listTop() || my >= listBottom()) {
			return false;
		}
		List<Setting<?>> settings = visibleSettings();
		for (int i = 0; i < settings.size(); i++) {
			int y = rowY(i);
			if (my < y || my >= y + ROW) {
				continue;
			}
			Setting<?> setting = settings.get(i);
			if (setting instanceof BoolSetting) {
				if (mx >= listLeft() && mx < listRight()) {
					((BoolSetting) setting).toggle();
					changed();
					return true;
				}
			} else if (setting instanceof IntSetting) {
				int[] t = sliderTrack(y);
				if (mx >= t[0] - 4 && mx < t[0] + t[2] + 4) {
					dragging = (IntSetting) setting;
					draggingTrack = t;
					drag(mx);
					return true;
				}
			} else if (setting instanceof ChoiceSetting) {
				int[] b = choiceBox(y);
				if (inside(mx, my, b[0], b[1], b[2], b[3])) {
					((ChoiceSetting) setting).cycle(mx < b[0] + 20 ? -1 : 1);
					changed();
					return true;
				}
			} else if (setting instanceof ColorSetting) {
				for (int c = 0; c < ColorSetting.PALETTE.length; c++) {
					int x = swatchX(c);
					if (mx >= x - 1 && mx < x + SWATCH + 1) {
						((ColorSetting) setting).set(ColorSetting.PALETTE[c]);
						changed();
						return true;
					}
				}
			}
			return false;
		}
		return false;
	}

	private void drag(double mx) {
		if (dragging != null && draggingTrack != null) {
			dragging.setFraction((float) ((mx - draggingTrack[0]) / (draggingTrack[2] - 1)));
		}
	}

	@Override
	public boolean mouseDragged(double mx, double my, int button) {
		if (dragging != null) {
			drag(mx);
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseReleased(double mx, double my, int button) {
		if (dragging != null) {
			dragging = null;
			draggingTrack = null;
			changed();
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double amount) {
		scroll -= (float) amount * 16f;
		clampScroll();
		return true;
	}

	private void changed() {
		// Settings can hide or show other settings, so the list height may change.
		clampScroll();
		core.saveConfig();
	}

	@Override
	public void onClose() {
		core.saveConfig();
	}

	private static boolean inside(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}
}

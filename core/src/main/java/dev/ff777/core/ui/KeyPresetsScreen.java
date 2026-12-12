package dev.ff777.core.ui;

import dev.ff777.core.FF777Core;
import dev.ff777.core.game.KeyBindingInfo;
import dev.ff777.core.module.KeyPresetsModule;
import dev.ff777.core.render.Canvas;
import dev.ff777.core.render.Theme;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Key binding presets (save the current keys, apply a saved set) and the keys that are bound twice. */
public final class KeyPresetsScreen extends UiScreen {
	private static final int HEADER = 30;
	private static final int FOOTER = 30;
	private static final int SLOT_ROW = 22;
	private static final int LINE = 12;

	private final KeyPresetsModule presets;
	private final UiScreen parent;
	private final List<UiButton> buttons = new ArrayList<UiButton>();
	private List<KeyBindingInfo> bindings = new ArrayList<KeyBindingInfo>();
	private List<String[]> conflicts = new ArrayList<String[]>();
	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private int scroll;
	private String message = "";

	public KeyPresetsScreen(FF777Core core, KeyPresetsModule presets, UiScreen parent) {
		super(core);
		this.presets = presets;
		this.parent = parent;
	}

	private void refresh() {
		bindings = core.game().keyBindings();
		conflicts = KeyPresetsModule.conflicts(bindings);
	}

	@Override
	protected void layout() {
		refresh();
		panelW = Math.min(440, width - 20);
		panelH = Math.min(290, height - 20);
		panelX = (width - panelW) / 2;
		panelY = (height - panelH) / 2;
		buttons.clear();
		int bw = 52;
		for (int i = 0; i < KeyPresetsModule.SLOTS; i++) {
			final int slot = i;
			int y = panelY + HEADER + i * SLOT_ROW + 2;
			int x = panelX + panelW - 10 - bw;
			buttons.add(new UiButton(core.lang().t("keypresets.clear"), UiButton.Style.GHOST, new Runnable() {
				@Override
				public void run() {
					presets.clear(slot);
					core.saveConfig();
					message = "";
				}
			}).bounds(x, y, bw, 18));
			x -= bw + 4;
			buttons.add(new UiButton(core.lang().t("keypresets.apply"), UiButton.Style.PRIMARY, new Runnable() {
				@Override
				public void run() {
					Map<String, String> keys = presets.preset(slot);
					if (keys != null) {
						core.game().applyKeyBindings(keys);
						refresh();
						message = core.lang().t("keypresets.applied", slot + 1);
					}
				}
			}).bounds(x, y, bw, 18));
			x -= bw + 4;
			buttons.add(new UiButton(core.lang().t("keypresets.save"), UiButton.Style.ACCENT, new Runnable() {
				@Override
				public void run() {
					refresh();
					if (!bindings.isEmpty()) {
						presets.store(slot, bindings);
						core.saveConfig();
						message = core.lang().t("keypresets.saved", slot + 1);
					}
				}
			}).bounds(x, y, bw, 18));
		}
		buttons.add(new UiButton(core.lang().t("settings.back"), UiButton.Style.PRIMARY, new Runnable() {
			@Override
			public void run() {
				core.saveConfig();
				if (parent != null) {
					core.host().open(parent);
				} else {
					core.host().close();
				}
			}
		}).bounds(panelX + panelW - 10 - 90, panelY + panelH - FOOTER + 6, 90, 18));
	}

	private int conflictsTop() {
		return panelY + HEADER + KeyPresetsModule.SLOTS * SLOT_ROW + 20;
	}

	private int conflictRows() {
		return Math.max(1, (panelY + panelH - FOOTER - conflictsTop() - 2) / LINE);
	}

	@Override
	public void render(Canvas canvas, int mx, int my, float partialTick) {
		canvas.rect(panelX, panelY, panelW, panelH, Theme.WHITE);
		canvas.outline(panelX, panelY, panelW, panelH, Theme.LINE);
		canvas.rect(panelX, panelY, panelW, 2, Theme.GOLD_500);
		canvas.text(core.lang().t("module.keypresets.name"), panelX + 10, panelY + 10, Theme.INK, false);
		if (!message.isEmpty()) {
			canvas.text(message, panelX + panelW - 10 - canvas.textWidth(message), panelY + 10, Theme.BLUE_700, false);
		}
		for (int i = 0; i < KeyPresetsModule.SLOTS; i++) {
			int y = panelY + HEADER + i * SLOT_ROW;
			if (i > 0) {
				canvas.rect(panelX + 10, y, panelW - 20, 1, Theme.LINE);
			}
			Map<String, String> keys = presets.preset(i);
			int ty = y + (SLOT_ROW - canvas.lineHeight()) / 2 + 1;
			canvas.text(core.lang().t("keypresets.slot", i + 1), panelX + 10, ty, Theme.INK, false);
			String state;
			if (keys == null) {
				state = core.lang().t("keypresets.emptySlot");
			} else {
				int diff = KeyPresetsModule.differences(keys, bindings);
				state = diff == 0 ? core.lang().t("keypresets.inUse") : core.lang().t("keypresets.differs", diff);
			}
			canvas.text(canvas.fit(state, panelW - 270), panelX + 80, ty, keys != null && !state.equals(core.lang().t("keypresets.inUse")) ? Theme.INK_MUTED
				: keys == null ? Theme.INK_MUTED : Theme.SUCCESS, false);
		}
		int top = conflictsTop();
		canvas.rect(panelX + 10, top - 16, panelW - 20, 1, Theme.LINE);
		canvas.text(core.lang().t("keypresets.conflicts", conflicts.size()), panelX + 10, top - 12, conflicts.isEmpty() ? Theme.INK_MUTED : Theme.DANGER, false);
		int rows = conflictRows();
		scroll = Math.max(0, Math.min(Math.max(0, conflicts.size() - rows), scroll));
		for (int row = 0; row < rows && scroll + row < conflicts.size(); row++) {
			String[] c = conflicts.get(scroll + row);
			int y = top + row * LINE;
			canvas.text(canvas.fit(c[0], 70), panelX + 10, y, Theme.BLUE_700, false);
			canvas.text(canvas.fit(c[1], panelW - 100), panelX + 84, y, Theme.INK, false);
		}
		canvas.rect(panelX, panelY + panelH - FOOTER, panelW, 1, Theme.LINE);
		for (UiButton b : buttons) {
			b.render(canvas, mx, my);
		}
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
		return false;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double amount) {
		scroll = Math.max(0, scroll + (amount > 0 ? -2 : 2));
		return true;
	}
}

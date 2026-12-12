package dev.ff777.core.widget;

import dev.ff777.core.game.ItemInfo;
import dev.ff777.core.module.Category;
import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.render.Canvas;
import dev.ff777.core.render.HudStyle;
import dev.ff777.core.render.Theme;
import java.util.List;

/** The three inventory rows above the hotbar, always visible, with the number of free slots. */
public final class InventoryWidget extends HudWidget {
	private static final int PAD = 3;
	private static final int CELL = 18;
	private static final int COLUMNS = 9;
	private static final int ROWS = 3;

	private final BoolSetting showEmpty = setting(new BoolSetting("showEmpty", true));
	private final BoolSetting hideWhenEmpty = setting(new BoolSetting("hideWhenEmpty", false));

	public InventoryWidget() {
		super("inventory", Category.HUD, false, Anchor.TOP_RIGHT);
	}

	static boolean allEmpty(List<ItemInfo> items) {
		for (ItemInfo info : items) {
			if (info != null) {
				return false;
			}
		}
		return true;
	}

	private boolean hidden(HudContext ctx) {
		if (ctx.preview()) {
			return false;
		}
		List<ItemInfo> items = ctx.game.inventory();
		return items.isEmpty() || (hideWhenEmpty.on() && allEmpty(items));
	}

	private boolean footer(HudContext ctx) {
		return showEmpty.on() && (ctx.sample() || ctx.game.emptySlots() >= 0);
	}

	@Override
	public int width(Canvas canvas, HudContext ctx) {
		return hidden(ctx) ? 0 : PAD * 2 + COLUMNS * CELL;
	}

	@Override
	public int height(Canvas canvas, HudContext ctx) {
		if (hidden(ctx)) {
			return 0;
		}
		return PAD * 2 + ROWS * CELL + (footer(ctx) ? canvas.lineHeight() + 2 : 0);
	}

	@Override
	public void render(Canvas canvas, HudContext ctx, int x, int y) {
		int w = width(canvas, ctx);
		int h = height(canvas, ctx);
		if (w == 0 || h == 0) {
			return;
		}
		HudStyle.panel(canvas, x, y, w, h);
		List<ItemInfo> items = ctx.sample() ? java.util.Collections.<ItemInfo>emptyList() : ctx.game.inventory();
		int cellColor = Theme.withAlpha(Theme.WHITE, 0x1A);
		for (int i = 0; i < COLUMNS * ROWS; i++) {
			int cx = x + PAD + (i % COLUMNS) * CELL;
			int cy = y + PAD + (i / COLUMNS) * CELL;
			canvas.rect(cx + 1, cy + 1, CELL - 2, CELL - 2, cellColor);
			ItemInfo info = i < items.size() ? items.get(i) : null;
			if (info != null) {
				canvas.itemWithCount(info.handle, cx + 1, cy + 1);
			}
		}
		if (footer(ctx)) {
			int empty = ctx.sample() ? 36 : ctx.game.emptySlots();
			String value = String.valueOf(empty);
			int ty = y + PAD + ROWS * CELL + 2;
			canvas.text(ctx.lang.t("hud.inventory.empty"), x + PAD + 1, ty, HudStyle.label(), HudStyle.shadow());
			canvas.text(value, x + w - PAD - 1 - canvas.textWidth(value), ty, empty == 0 ? Theme.DANGER : empty <= 3 ? Theme.GOLD_300 : HudStyle.value(),
				HudStyle.shadow());
		}
	}
}

package dev.ff777.core.widget;

import dev.ff777.core.game.EquipSlot;
import dev.ff777.core.game.ItemInfo;
import dev.ff777.core.game.ItemKind;
import dev.ff777.core.module.Category;
import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.module.setting.IntSetting;
import dev.ff777.core.render.Canvas;
import dev.ff777.core.render.HudStyle;
import dev.ff777.core.render.Theme;

/**
 * How many of the held block (or, with a bow, how many arrows) are left in the whole inventory.
 * Turns red and blinks at or below the warning amount, so bridging never ends by surprise.
 */
public final class BlockCounterWidget extends HudWidget {
	private static final int PAD = 3;
	private static final int ICON = 16;

	private final IntSetting warnAt = setting(new IntSetting("warnAt", 16, 0, 64));
	private final BoolSetting arrows = setting(new BoolSetting("arrows", true));

	public BlockCounterWidget() {
		super("blocks", Category.UTILITY, false, Anchor.BELOW_CROSSHAIR);
	}

	/** {icon handle or null, count} for this frame, or null when there is nothing to show. */
	private Object[] state(HudContext ctx) {
		if (ctx.sample()) {
			return ctx.editing ? new Object[] {null, 48} : null;
		}
		ItemInfo held = ctx.game.equipment(EquipSlot.MAINHAND);
		if (held != null && held.kind == ItemKind.BLOCK) {
			return new Object[] {held.handle, ctx.game.countLikeHeld()};
		}
		if (held != null && held.kind == ItemKind.RANGED_WEAPON && arrows.on()) {
			return new Object[] {held.handle, ctx.game.countItems(ItemKind.ARROW)};
		}
		return ctx.editing ? new Object[] {null, ctx.game.countItems(ItemKind.BLOCK)} : null;
	}

	static String text(int count) {
		// Stacks are what players think in when bridging: "3x64+12".
		if (count >= 64) {
			int stacks = count / 64;
			int rest = count % 64;
			return count + " (" + stacks + "x64" + (rest > 0 ? "+" + rest : "") + ")";
		}
		return String.valueOf(count);
	}

	@Override
	public int width(Canvas canvas, HudContext ctx) {
		Object[] s = state(ctx);
		if (s == null) {
			return 0;
		}
		int text = canvas.textWidth(text((Integer) s[1]));
		return PAD + (s[0] != null ? ICON + 3 : 0) + text + PAD;
	}

	@Override
	public int height(Canvas canvas, HudContext ctx) {
		Object[] s = state(ctx);
		if (s == null) {
			return 0;
		}
		return PAD * 2 + (s[0] != null ? ICON : canvas.lineHeight());
	}

	@Override
	public void render(Canvas canvas, HudContext ctx, int x, int y) {
		Object[] s = state(ctx);
		if (s == null) {
			return;
		}
		int count = (Integer) s[1];
		HudStyle.panel(canvas, x, y, width(canvas, ctx), height(canvas, ctx));
		int tx = x + PAD;
		int ty = y + PAD;
		if (s[0] != null) {
			canvas.item(s[0], tx, ty);
			tx += ICON + 3;
			ty += (ICON - canvas.lineHeight()) / 2 + 1;
		}
		int color = HudStyle.value();
		if (count <= warnAt.value()) {
			boolean blinkOn = (ctx.nowNanos / 250_000_000L) % 2 == 0;
			color = blinkOn ? Theme.DANGER : Theme.withAlpha(Theme.DANGER, 0x88);
		}
		canvas.text(text(count), tx, ty, color, HudStyle.shadow());
	}
}

package dev.ff777.core.widget;

import dev.ff777.core.game.EquipSlot;
import dev.ff777.core.game.ItemInfo;
import dev.ff777.core.module.Category;
import dev.ff777.core.render.Canvas;
import dev.ff777.core.render.HudStyle;
import dev.ff777.core.render.Theme;
import java.util.ArrayList;
import java.util.List;

/** Armor pieces and held items with remaining durability (or stack size). */
public final class ArmorWidget extends HudWidget {
	private static final EquipSlot[] SLOTS = {
		EquipSlot.HEAD, EquipSlot.CHEST, EquipSlot.LEGS, EquipSlot.FEET, EquipSlot.MAINHAND, EquipSlot.OFFHAND
	};
	private static final int PAD = 3;
	private static final int ICON = 16;
	private static final int ROW_GAP = 1;

	public ArmorWidget() {
		super("armor", Category.HUD, true, Anchor.RIGHT_CENTER);
	}

	private static List<ItemInfo> items(HudContext ctx) {
		List<ItemInfo> out = new ArrayList<ItemInfo>();
		if (ctx.sample()) {
			return out;
		}
		for (EquipSlot slot : SLOTS) {
			ItemInfo info = ctx.game.equipment(slot);
			if (info != null) {
				out.add(info);
			}
		}
		return out;
	}

	static String label(ItemInfo info) {
		if (info.damageable && info.maxDamage > 0) {
			return String.valueOf(info.remaining());
		}
		return info.count > 1 ? String.valueOf(info.count) : "";
	}

	/** Green above 50 %, gold above 20 %, red below. */
	static int color(ItemInfo info) {
		float f = info.durabilityFraction();
		if (f > 0.5f) {
			return HudStyle.value();
		}
		return f > 0.2f ? Theme.GOLD_300 : Theme.DANGER;
	}

	@Override
	public int width(Canvas canvas, HudContext ctx) {
		List<ItemInfo> items = items(ctx);
		if (items.isEmpty()) {
			return ctx.editing ? PAD * 2 + canvas.textWidth(ctx.lang.t("hud.armor.empty")) : 0;
		}
		int text = 0;
		for (ItemInfo info : items) {
			text = Math.max(text, canvas.textWidth(label(info)));
		}
		return PAD + ICON + (text > 0 ? 3 + text : 0) + PAD;
	}

	@Override
	public int height(Canvas canvas, HudContext ctx) {
		List<ItemInfo> items = items(ctx);
		if (items.isEmpty()) {
			return ctx.editing ? PAD * 2 + canvas.lineHeight() : 0;
		}
		return PAD * 2 + items.size() * ICON + (items.size() - 1) * ROW_GAP;
	}

	@Override
	public void render(Canvas canvas, HudContext ctx, int x, int y) {
		List<ItemInfo> items = items(ctx);
		int w = width(canvas, ctx);
		int h = height(canvas, ctx);
		if (w == 0 || h == 0) {
			return;
		}
		HudStyle.panel(canvas, x, y, w, h);
		if (items.isEmpty()) {
			canvas.text(ctx.lang.t("hud.armor.empty"), x + PAD, y + PAD, HudStyle.label(), HudStyle.shadow());
			return;
		}
		int rowY = y + PAD;
		for (ItemInfo info : items) {
			canvas.item(info.handle, x + PAD, rowY);
			String label = label(info);
			if (!label.isEmpty()) {
				canvas.text(label, x + PAD + ICON + 3, rowY + (ICON - canvas.lineHeight()) / 2 + 1, color(info), HudStyle.shadow());
			}
			rowY += ICON + ROW_GAP;
		}
	}
}

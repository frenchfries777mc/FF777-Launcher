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
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Short warnings under the crosshair: equipment about to break, and a totem that was just used. */
public final class WarningsWidget extends HudWidget {
	private static final long SHOW_NANOS = 3_000_000_000L;
	private static final int MAX = 3;
	private static final int PAD = 4;
	private static final EquipSlot[] SLOTS = EquipSlot.values();

	private final BoolSetting durability = setting(new BoolSetting("durability", true));
	private final IntSetting threshold = setting(new IntSetting("threshold", 10, 5, 50).format(new IntSetting.Format() {
		@Override
		public String format(int value) {
			return value + "%";
		}
	}));
	private final BoolSetting totem = setting(new BoolSetting("totem", true));

	private static final class Warning {
		final String text;
		final int color;
		final long until;

		Warning(String text, int color, long until) {
			this.text = text;
			this.color = color;
			this.until = until;
		}
	}

	private final List<Warning> warnings = new ArrayList<Warning>();
	/** Item per slot that was already warned about, so each item warns once until repaired or swapped. */
	private final Map<EquipSlot, String> warned = new EnumMap<EquipSlot, String>(EquipSlot.class);
	private int totemCheckIn = -1;

	public WarningsWidget() {
		super("warnings", Category.PVP, false, Anchor.BELOW_CROSSHAIR);
		threshold.visibleWhen(new dev.ff777.core.module.setting.Setting.Visibility() {
			@Override
			public boolean visible() {
				return durability.on();
			}
		});
	}

	/** Called by the core when the game shows the totem animation for the player. */
	public void onTotemUsed() {
		// The inventory is updated by a separate packet; count a moment later.
		totemCheckIn = 3;
	}

	@Override
	public void tick(HudContext ctx) {
		if (!ctx.game.inWorld()) {
			warned.clear();
			warnings.clear();
			return;
		}
		if (totemCheckIn >= 0 && totemCheckIn-- == 0 && totem.on() && isActive()) {
			int left = ctx.game.countItems(ItemKind.TOTEM);
			add(ctx.lang.t("hud.warn.totem", left), left == 0 ? Theme.DANGER : Theme.GOLD_300, ctx.nowNanos);
		}
		for (EquipSlot slot : SLOTS) {
			ItemInfo info = ctx.game.equipment(slot);
			if (info == null || !info.damageable || info.maxDamage <= 0) {
				warned.remove(slot);
				continue;
			}
			String signature = info.name + "#" + info.maxDamage;
			boolean low = info.durabilityFraction() * 100f <= threshold.value();
			if (!low) {
				warned.remove(slot);
			} else if (!signature.equals(warned.get(slot))) {
				warned.put(slot, signature);
				if (durability.on() && isActive()) {
					String name = info.name.isEmpty() ? ctx.lang.t("hud.warn.item") : info.name;
					add(ctx.lang.t("hud.warn.durability", name, info.remaining()), Theme.DANGER, ctx.nowNanos);
				}
			}
		}
	}

	private void add(String text, int color, long now) {
		warnings.add(new Warning(text, color, now + SHOW_NANOS));
		while (warnings.size() > MAX) {
			warnings.remove(0);
		}
	}

	private List<Warning> visible(HudContext ctx) {
		List<Warning> out = new ArrayList<Warning>();
		for (Iterator<Warning> it = warnings.iterator(); it.hasNext();) {
			Warning w = it.next();
			if (w.until <= ctx.nowNanos) {
				it.remove();
			} else {
				out.add(w);
			}
		}
		if (out.isEmpty() && ctx.preview()) {
			out.add(new Warning(ctx.lang.t("hud.warn.sample"), Theme.DANGER, ctx.nowNanos + 1));
		}
		return out;
	}

	@Override
	public int width(Canvas canvas, HudContext ctx) {
		int w = 0;
		for (Warning warning : visible(ctx)) {
			w = Math.max(w, canvas.textWidth(warning.text));
		}
		return w == 0 ? 0 : w + PAD * 2;
	}

	@Override
	public int height(Canvas canvas, HudContext ctx) {
		int n = visible(ctx).size();
		return n == 0 ? 0 : PAD * 2 + n * (canvas.lineHeight() + 2) - 2;
	}

	@Override
	public void render(Canvas canvas, HudContext ctx, int x, int y) {
		List<Warning> list = visible(ctx);
		if (list.isEmpty()) {
			return;
		}
		int w = width(canvas, ctx);
		HudStyle.panel(canvas, x, y, w, height(canvas, ctx));
		int rowY = y + PAD;
		for (Warning warning : list) {
			canvas.centeredText(warning.text, x + w / 2, rowY, warning.color, HudStyle.shadow());
			rowY += canvas.lineHeight() + 2;
		}
	}
}

package dev.ff777.core.widget;

import dev.ff777.core.game.CooldownInfo;
import dev.ff777.core.module.Category;
import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.render.Canvas;
import dev.ff777.core.render.HudStyle;
import dev.ff777.core.render.Theme;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Items on cooldown (ender pearl, shield, chorus fruit, wind charge...) with the time left. The game only shows
 * these as a grey overlay on the hotbar slot; this widget shows the same cooldown as seconds and a bar.
 * <p>The game gives the remaining part of a cooldown, not its length, so the seconds are worked out from how fast
 * that part goes down while we watch it.
 */
public final class ItemCooldownWidget extends HudWidget {
	private static final int PAD = 3;
	private static final int ICON = 16;
	private static final int ROW_GAP = 2;
	private static final int BAR_H = 2;

	private final BoolSetting showNames = setting(new BoolSetting("showNames", false));

	private final Map<String, long[]> firstSeen = new HashMap<String, long[]>();
	private List<CooldownInfo> current = new ArrayList<CooldownInfo>();

	public ItemCooldownWidget() {
		super("itemcooldown", Category.PVP, true, Anchor.RIGHT_CENTER);
	}

	@Override
	public void tick(HudContext ctx) {
		if (!isActive() || ctx.sample() || !ctx.game.hasItemCooldowns()) {
			current = new ArrayList<CooldownInfo>();
			firstSeen.clear();
			return;
		}
		List<CooldownInfo> live = new ArrayList<CooldownInfo>(ctx.game.itemCooldowns());
		Map<String, long[]> keep = new HashMap<String, long[]>();
		for (CooldownInfo info : live) {
			long[] seen = firstSeen.get(info.key);
			if (seen == null || Float.intBitsToFloat((int) seen[1]) < info.remaining) {
				// New cooldown (or the item was used again): start measuring from here.
				seen = new long[] {ctx.nowNanos, Float.floatToIntBits(info.remaining)};
			}
			keep.put(info.key, seen);
		}
		firstSeen.clear();
		firstSeen.putAll(keep);
		current = live;
	}

	/** Seconds left, or -1 while the speed of the cooldown is not known yet. */
	float secondsLeft(CooldownInfo info, long nowNanos) {
		long[] seen = firstSeen.get(info.key);
		if (seen == null) {
			return -1f;
		}
		return secondsLeft(Float.intBitsToFloat((int) seen[1]), info.remaining, (nowNanos - seen[0]) / 1e9f);
	}

	/** From the remaining part at the start ({@code from}) and now ({@code to}) after {@code elapsed} seconds. */
	static float secondsLeft(float from, float to, float elapsed) {
		float done = from - to;
		if (done < 0.02f || elapsed <= 0f) {
			return -1f;
		}
		return to * elapsed / done;
	}

	private List<Row> rows(HudContext ctx) {
		List<Row> out = new ArrayList<Row>();
		if (ctx.preview() && (current.isEmpty() || ctx.sample())) {
			if (ctx.editing) {
				out.add(new Row(null, ctx.lang.t("hud.itemcooldown.sample"), 0.6f, "9.6s"));
			}
			return out;
		}
		for (CooldownInfo info : current) {
			float s = secondsLeft(info, ctx.nowNanos);
			out.add(new Row(info.handle, info.name, info.remaining, s < 0 ? "..." : Fmt.decimal(s, 1) + "s"));
		}
		return out;
	}

	private String label(Row row) {
		return showNames.on() ? row.name + "  " + row.time : row.time;
	}

	@Override
	public int width(Canvas canvas, HudContext ctx) {
		List<Row> rows = rows(ctx);
		if (rows.isEmpty()) {
			return 0;
		}
		int text = canvas.textWidth("00.0s");
		for (Row row : rows) {
			text = Math.max(text, canvas.textWidth(label(row)));
		}
		return PAD + ICON + 4 + text + PAD;
	}

	@Override
	public int height(Canvas canvas, HudContext ctx) {
		int n = rows(ctx).size();
		return n == 0 ? 0 : PAD * 2 + n * (ICON + BAR_H) + (n - 1) * ROW_GAP;
	}

	@Override
	public void render(Canvas canvas, HudContext ctx, int x, int y) {
		List<Row> rows = rows(ctx);
		if (rows.isEmpty()) {
			return;
		}
		int w = width(canvas, ctx);
		HudStyle.panel(canvas, x, y, w, height(canvas, ctx));
		int rowY = y + PAD;
		for (Row row : rows) {
			if (row.handle != null) {
				canvas.item(row.handle, x + PAD, rowY);
			} else {
				canvas.rect(x + PAD + 3, rowY + 3, ICON - 6, ICON - 6, Theme.BLUE_300);
			}
			canvas.text(label(row), x + PAD + ICON + 4, rowY + (ICON - canvas.lineHeight()) / 2 + 1,
				row.remaining < 0.15f ? Theme.GOLD_300 : HudStyle.value(), HudStyle.shadow());
			int barW = w - PAD * 2;
			canvas.rect(x + PAD, rowY + ICON, barW, BAR_H, Theme.withAlpha(Theme.WHITE, 0x33));
			canvas.rect(x + PAD, rowY + ICON, Math.round(barW * row.remaining), BAR_H, Theme.BLUE_300);
			rowY += ICON + BAR_H + ROW_GAP;
		}
	}

	private static final class Row {
		final Object handle;
		final String name;
		final float remaining;
		final String time;

		Row(Object handle, String name, float remaining, String time) {
			this.handle = handle;
			this.name = name;
			this.remaining = remaining;
			this.time = time;
		}
	}
}

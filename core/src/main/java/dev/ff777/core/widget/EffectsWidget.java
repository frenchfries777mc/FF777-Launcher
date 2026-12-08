package dev.ff777.core.widget;

import dev.ff777.core.game.EffectInfo;
import dev.ff777.core.module.Category;
import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.render.Canvas;
import dev.ff777.core.render.HudStyle;
import dev.ff777.core.render.Theme;
import java.util.ArrayList;
import java.util.List;

/** Active status effects with icon, level and remaining time; can replace the vanilla effect icons. */
public final class EffectsWidget extends HudWidget {
	private static final int PAD = 3;
	private static final int ICON = 18;
	private static final int ROW_GAP = 2;
	/** Like vanilla: blink during the last 10 seconds. */
	private static final int BLINK_TICKS = 200;

	private final BoolSetting hideVanilla = setting(new BoolSetting("hideVanilla", true));
	private final BoolSetting showNames = setting(new BoolSetting("showNames", true));

	public EffectsWidget() {
		super("effects", Category.HUD, false, Anchor.TOP_RIGHT);
	}

	/** Whether the adapter should skip the vanilla effect icons in the corner. */
	public boolean hidesVanilla() {
		return isActive() && hideVanilla.on();
	}

	private List<EffectInfo> effects(HudContext ctx) {
		List<EffectInfo> live = ctx.sample() ? new ArrayList<EffectInfo>() : ctx.game.effects();
		if (!live.isEmpty() || !ctx.editing) {
			return live;
		}
		// In the HUD editor the widget must stay visible (and movable) even without effects.
		List<EffectInfo> out = new ArrayList<EffectInfo>();
		out.add(new EffectInfo(null, ctx.lang.t("hud.effects.sample1"), 1, 1800, false, true));
		out.add(new EffectInfo(null, ctx.lang.t("hud.effects.sample2"), 0, 150, false, true));
		return out;
	}

	private String line(EffectInfo effect) {
		return showNames.on() ? effect.displayName() + "  " + effect.time() : effect.time();
	}

	@Override
	public int width(Canvas canvas, HudContext ctx) {
		int text = 0;
		List<EffectInfo> list = effects(ctx);
		if (list.isEmpty()) {
			return 0;
		}
		for (EffectInfo effect : list) {
			text = Math.max(text, canvas.textWidth(line(effect)));
		}
		return PAD + ICON + 4 + text + PAD;
	}

	@Override
	public int height(Canvas canvas, HudContext ctx) {
		int n = effects(ctx).size();
		return n == 0 ? 0 : PAD * 2 + n * ICON + (n - 1) * ROW_GAP;
	}

	@Override
	public void render(Canvas canvas, HudContext ctx, int x, int y) {
		List<EffectInfo> list = effects(ctx);
		if (list.isEmpty()) {
			return;
		}
		HudStyle.panel(canvas, x, y, width(canvas, ctx), height(canvas, ctx));
		int rowY = y + PAD;
		for (EffectInfo effect : list) {
			boolean ending = !effect.infinite && effect.durationTicks <= BLINK_TICKS;
			boolean dim = ending && (ctx.nowNanos / 300_000_000L) % 2 == 1;
			if (effect.handle != null && !dim) {
				canvas.effectIcon(effect.handle, x + PAD, rowY, ICON);
			} else if (effect.handle == null) {
				canvas.rect(x + PAD + 2, rowY + 2, ICON - 4, ICON - 4, effect.beneficial ? Theme.BLUE_300 : Theme.DANGER);
			}
			int textY = rowY + (ICON - canvas.lineHeight()) / 2 + 1;
			int color = effect.beneficial ? HudStyle.value() : Theme.withAlpha(0xFFFF8A8A, 0xFF);
			canvas.text(line(effect), x + PAD + ICON + 4, textY, ending ? Theme.GOLD_300 : color, HudStyle.shadow());
			rowY += ICON + ROW_GAP;
		}
	}
}

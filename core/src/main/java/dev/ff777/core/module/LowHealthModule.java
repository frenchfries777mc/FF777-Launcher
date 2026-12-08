package dev.ff777.core.module;

import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.module.setting.IntSetting;
import dev.ff777.core.render.Canvas;
import dev.ff777.core.render.Theme;
import dev.ff777.core.widget.HudContext;

/** Red glow around the screen edges when the player's own health is low (counting absorption hearts). */
public final class LowHealthModule extends Module {
	private static final int BANDS = 8;

	private final IntSetting threshold = setting(new IntSetting("threshold", 6, 2, 16).format(new IntSetting.Format() {
		@Override
		public String format(int value) {
			// Health points; a heart is two.
			return (value % 2 == 0 ? String.valueOf(value / 2) : (value / 2) + ".5") + " ❤";
		}
	}));
	private final IntSetting strength = setting(new IntSetting("strength", 60, 20, 100).format(new IntSetting.Format() {
		@Override
		public String format(int value) {
			return value + "%";
		}
	}));
	private final BoolSetting pulse = setting(new BoolSetting("pulse", true));

	public LowHealthModule() {
		super("lowhealth", Category.PVP, true);
	}

	/** 0 when healthy, rising to 1 as health falls from the threshold to zero. */
	public float intensity(float health, float absorption, boolean dead) {
		if (dead) {
			return 0f;
		}
		float total = health + absorption;
		float limit = threshold.value();
		if (total >= limit) {
			return 0f;
		}
		return Math.max(0.45f, 1f - total / limit);
	}

	public void render(Canvas canvas, HudContext ctx) {
		if (!isActive() || ctx.sample()) {
			return;
		}
		float level = intensity(ctx.game.health(), ctx.game.absorption(), ctx.game.dead() || ctx.game.spectator());
		if (level <= 0f) {
			return;
		}
		if (pulse.on()) {
			double t = (ctx.nowNanos / 1e9) * Math.PI * 2 * (0.8 + level);
			level *= 0.75f + 0.25f * (float) Math.sin(t);
		}
		int w = canvas.width();
		int h = canvas.height();
		int band = Math.max(2, Math.min(w, h) / 28);
		float max = 0.85f * strength.value() / 100f * level;
		for (int i = 0; i < BANDS; i++) {
			int alpha = Math.round(255 * max * (BANDS - i) / BANDS);
			if (alpha <= 0) {
				continue;
			}
			int color = Theme.withAlpha(Theme.DANGER, alpha);
			int o = i * band;
			canvas.fill(o, o, w - o, o + band, color);
			canvas.fill(o, h - o - band, w - o, h - o, color);
			canvas.fill(o, o + band, o + band, h - o - band, color);
			canvas.fill(w - o - band, o + band, w - o, h - o - band, color);
		}
	}
}

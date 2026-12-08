package dev.ff777.core.widget;

import dev.ff777.core.module.Category;
import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.render.Canvas;
import dev.ff777.core.render.HudStyle;
import dev.ff777.core.render.Theme;

/** Attack strength as a bar (the same value as the vanilla attack indicator), movable and always readable. */
public final class CooldownWidget extends HudWidget {
	private static final int BAR_W = 60;
	private static final int BAR_H = 4;
	private static final int PAD = 3;

	private final BoolSetting alwaysShow = setting(new BoolSetting("alwaysShow", false));

	public CooldownWidget() {
		super("cooldown", Category.PVP, false, Anchor.BELOW_CROSSHAIR);
	}

	private float value(HudContext ctx) {
		return ctx.sample() ? 0.6f : Math.max(0f, Math.min(1f, ctx.game.attackCooldown()));
	}

	private boolean visible(HudContext ctx) {
		if (!ctx.game.hasAttackCooldown()) {
			return false; // nothing to show on 1.8 and older, not even in the editor
		}
		return ctx.editing || alwaysShow.on() || value(ctx) < 1f;
	}

	@Override
	public int width(Canvas canvas, HudContext ctx) {
		return visible(ctx) ? BAR_W + PAD * 2 : 0;
	}

	@Override
	public int height(Canvas canvas, HudContext ctx) {
		return visible(ctx) ? BAR_H + PAD * 2 : 0;
	}

	@Override
	public void render(Canvas canvas, HudContext ctx, int x, int y) {
		float v = value(ctx);
		HudStyle.panel(canvas, x, y, BAR_W + PAD * 2, BAR_H + PAD * 2);
		canvas.rect(x + PAD, y + PAD, BAR_W, BAR_H, Theme.withAlpha(Theme.WHITE, 0x33));
		int fill = Math.round(BAR_W * v);
		canvas.rect(x + PAD, y + PAD, fill, BAR_H, v >= 1f ? Theme.GOLD_500 : Theme.BLUE_300);
	}
}

package dev.ff777.core.widget;

import dev.ff777.core.game.UseKind;
import dev.ff777.core.module.Category;
import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.render.Canvas;
import dev.ff777.core.render.HudStyle;
import dev.ff777.core.render.Theme;

/**
 * How far the player's own bow, crossbow or trident is drawn, and whether their shield is up yet.
 * <p>The same numbers the game shows through the item animation, as a bar.
 */
public final class UseBarWidget extends HudWidget {
	private static final int BAR_W = 60;
	private static final int BAR_H = 4;
	private static final int PAD = 3;
	/** A shield only blocks after it has been raised for this many ticks (1.9 and later). */
	static final int SHIELD_DELAY = 5;

	private final BoolSetting ranged = setting(new BoolSetting("ranged", true));
	private final BoolSetting shield = setting(new BoolSetting("shield", true));
	private final BoolSetting percent = setting(new BoolSetting("percent", true));

	public UseBarWidget() {
		super("usebar", Category.PVP, false, Anchor.BELOW_CROSSHAIR);
	}

	/** Charge in [0, 1] for {@code kind} after {@code ticks} of use. */
	public static float charge(UseKind kind, int ticks, int crossbowTicks, boolean shieldDelay) {
		float t = Math.max(0, ticks);
		switch (kind) {
		case BOW: {
			// The game's own arrow power curve: full after one second.
			float f = t / 20f;
			return Math.min(1f, (f * f + f * 2f) / 3f);
		}
		case CROSSBOW:
			return Math.min(1f, t / Math.max(1, crossbowTicks));
		case TRIDENT:
			return Math.min(1f, t / 10f);
		case SHIELD:
			return shieldDelay ? Math.min(1f, t / SHIELD_DELAY) : 1f;
		default:
			return 0f;
		}
	}

	private UseKind kind(HudContext ctx) {
		if (ctx.preview()) {
			return UseKind.BOW;
		}
		UseKind kind = ctx.game.useKind();
		if (kind == UseKind.SHIELD) {
			return shield.on() ? kind : UseKind.NONE;
		}
		if (kind == UseKind.BOW || kind == UseKind.CROSSBOW || kind == UseKind.TRIDENT) {
			return ranged.on() ? kind : UseKind.NONE;
		}
		return UseKind.NONE;
	}

	private float charge(HudContext ctx, UseKind kind) {
		if (ctx.preview()) {
			return 0.7f;
		}
		return charge(kind, ctx.game.useTicks(), ctx.game.useChargeTicks(), ctx.game.hasAttackCooldown());
	}

	private String label(HudContext ctx, UseKind kind, float charge) {
		if (kind == UseKind.SHIELD) {
			return ctx.lang.t(charge >= 1f ? "hud.usebar.blocking" : "hud.usebar.raising");
		}
		return percent.on() ? Math.round(charge * 100) + "%" : "";
	}

	@Override
	public int width(Canvas canvas, HudContext ctx) {
		UseKind kind = kind(ctx);
		if (kind == UseKind.NONE) {
			return 0;
		}
		return Math.max(BAR_W, canvas.textWidth(label(ctx, kind, charge(ctx, kind)))) + PAD * 2;
	}

	@Override
	public int height(Canvas canvas, HudContext ctx) {
		UseKind kind = kind(ctx);
		if (kind == UseKind.NONE) {
			return 0;
		}
		boolean text = !label(ctx, kind, charge(ctx, kind)).isEmpty();
		return PAD * 2 + BAR_H + (text ? canvas.lineHeight() + 1 : 0);
	}

	@Override
	public void render(Canvas canvas, HudContext ctx, int x, int y) {
		UseKind kind = kind(ctx);
		if (kind == UseKind.NONE) {
			return;
		}
		float charge = charge(ctx, kind);
		String label = label(ctx, kind, charge);
		int w = width(canvas, ctx);
		HudStyle.panel(canvas, x, y, w, height(canvas, ctx));
		int by = y + PAD;
		int color = charge >= 1f ? Theme.GOLD_300 : HudStyle.value();
		if (!label.isEmpty()) {
			canvas.centeredText(label, x + w / 2, by, color, HudStyle.shadow());
			by += canvas.lineHeight() + 1;
		}
		int bw = w - PAD * 2;
		canvas.rect(x + PAD, by, bw, BAR_H, Theme.withAlpha(Theme.WHITE, 0x33));
		canvas.rect(x + PAD, by, Math.round(bw * charge), BAR_H, color);
	}
}

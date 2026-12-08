package dev.ff777.core.widget;

import dev.ff777.core.module.Category;
import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.module.setting.IntSetting;
import dev.ff777.core.render.Canvas;
import dev.ff777.core.render.HudStyle;
import dev.ff777.core.render.Theme;

/** A strip at the top of the screen showing which way the player faces, like the F3 "Facing" line. */
public final class CompassWidget extends HudWidget {
	private static final int HEIGHT = 16;
	/** Degrees shown on each side of the center. */
	private static final int HALF_VIEW = 90;

	private final IntSetting width = setting(new IntSetting("width", 180, 100, 320));
	private final BoolSetting showDegrees = setting(new BoolSetting("showDegrees", true));

	public CompassWidget() {
		super("compass", Category.HUD, false, Anchor.TOP_CENTER);
	}

	/** Compass bearing in [0, 360): 0 = north, 90 = east, from Minecraft's yaw (0 = south). */
	public static float bearing(float yaw) {
		float b = (yaw + 180f) % 360f;
		return b < 0 ? b + 360f : b;
	}

	@Override
	public int width(Canvas canvas, HudContext ctx) {
		return width.value();
	}

	@Override
	public int height(Canvas canvas, HudContext ctx) {
		return HEIGHT + (showDegrees.on() ? canvas.lineHeight() + 1 : 0);
	}

	@Override
	public void render(Canvas canvas, HudContext ctx, int x, int y) {
		int w = width.value();
		HudStyle.panel(canvas, x, y, w, HEIGHT);
		float heading = ctx.sample() ? 30f : bearing(ctx.game.yaw());
		float pxPerDeg = (w - 8) / (float) (HALF_VIEW * 2);
		int center = x + w / 2;
		for (int deg = 0; deg < 360; deg += 15) {
			float diff = deg - heading;
			diff = ((diff + 540f) % 360f) - 180f;
			if (Math.abs(diff) > HALF_VIEW + 10) {
				continue;
			}
			int px = center + Math.round(diff * pxPerDeg);
			// No clipping (it does not follow the widget's size transform): skip marks that would stick out.
			if (px < x + 3 || px > x + w - 4) {
				continue;
			}
			if (deg % 90 == 0) {
				String label = ctx.lang.t("hud.compass." + (deg == 0 ? "n" : deg == 90 ? "e" : deg == 180 ? "s" : "w"));
				if (!fits(canvas, label, px, x, w)) {
					continue;
				}
				int color = deg == 0 ? Theme.DANGER : HudStyle.value();
				canvas.text(label, px - canvas.textWidth(label) / 2, y + (HEIGHT - canvas.lineHeight()) / 2 + 1, color, HudStyle.shadow());
			} else if (deg % 45 == 0) {
				String label = ctx.lang.t("hud.compass." + (deg == 45 ? "ne" : deg == 135 ? "se" : deg == 225 ? "sw" : "nw"));
				if (!fits(canvas, label, px, x, w)) {
					continue;
				}
				canvas.text(label, px - canvas.textWidth(label) / 2, y + (HEIGHT - canvas.lineHeight()) / 2 + 1, HudStyle.label(), HudStyle.shadow());
			} else {
				canvas.rect(px, y + HEIGHT - 5, 1, 3, HudStyle.label());
			}
		}
		canvas.rect(center, y, 1, 3, Theme.GOLD_500);
		canvas.rect(center, y + HEIGHT - 2, 1, 2, Theme.GOLD_500);
		if (showDegrees.on()) {
			String deg = Math.round(heading) % 360 + "°";
			int tw = canvas.textWidth(deg) + 6;
			HudStyle.panel(canvas, center - tw / 2, y + HEIGHT + 1, tw, canvas.lineHeight());
			canvas.text(deg, center - tw / 2 + 3, y + HEIGHT + 2, HudStyle.value(), HudStyle.shadow());
		}
	}

	private static boolean fits(Canvas canvas, String label, int px, int x, int w) {
		int half = canvas.textWidth(label) / 2;
		return px - half >= x + 2 && px + half <= x + w - 2;
	}
}

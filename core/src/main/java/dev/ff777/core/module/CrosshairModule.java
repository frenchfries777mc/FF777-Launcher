package dev.ff777.core.module;

import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.module.setting.ChoiceSetting;
import dev.ff777.core.module.setting.ColorSetting;
import dev.ff777.core.module.setting.IntSetting;
import dev.ff777.core.module.setting.Setting;
import dev.ff777.core.render.Canvas;
import dev.ff777.core.render.Theme;
import java.util.ArrayList;
import java.util.List;

/**
 * Custom crosshair drawn in place of the vanilla one. The adapter only swaps the crosshair image, so the
 * game still decides when a crosshair is shown (first person, not in F1/debug) and keeps its own attack
 * indicator. Optional hit feedback tints it for a moment after a confirmed hit.
 */
public final class CrosshairModule extends Module {
	public static final long HIT_FLASH_NANOS = 200_000_000L;
	private static final int OUTLINE = Theme.withAlpha(0xFF000000, 0xAA);
	private static final int MAX_RADIUS = 14;

	private final ChoiceSetting style = setting(new ChoiceSetting("style", "cross", "cross", "t", "dot", "circle", "x"));
	private final IntSetting size = setting(new IntSetting("size", 5, 1, 12));
	private final IntSetting gap = setting(new IntSetting("gap", 2, 0, 8));
	private final IntSetting thickness = setting(new IntSetting("thickness", 1, 1, 4));
	private final ColorSetting color = setting(new ColorSetting("color", Theme.WHITE));
	private final BoolSetting outline = setting(new BoolSetting("outline", true));
	private final BoolSetting centerDot = setting(new BoolSetting("centerDot", false));
	private final BoolSetting hitFlash = setting(new BoolSetting("hitFlash", true));
	private final ColorSetting hitColor = setting(new ColorSetting("hitColor", 0xFFEF4444));

	public CrosshairModule() {
		super("crosshair", Category.PVP, false);
		Setting.Visibility notDot = new Setting.Visibility() {
			@Override
			public boolean visible() {
				return !style.is("dot");
			}
		};
		size.visibleWhen(notDot);
		gap.visibleWhen(notDot);
		centerDot.visibleWhen(notDot);
		hitColor.visibleWhen(new Setting.Visibility() {
			@Override
			public boolean visible() {
				return hitFlash.on();
			}
		});
	}

	/** Color for this frame: the hit color right after a confirmed hit, otherwise the chosen color. */
	public int currentColor(long sinceHitNanos) {
		if (hitFlash.on() && sinceHitNanos >= 0 && sinceHitNanos < HIT_FLASH_NANOS) {
			return hitColor.argb();
		}
		return color.argb();
	}

	/** Draws the crosshair centered on pixel (cx, cy). */
	public void render(Canvas canvas, int cx, int cy, int argb) {
		List<int[]> rects = shape(cx, cy);
		if (outline.on()) {
			for (int[] r : rects) {
				canvas.fill(r[0] - 1, r[1] - 1, r[2] + 1, r[3] + 1, OUTLINE);
			}
		}
		for (int[] r : rects) {
			canvas.fill(r[0], r[1], r[2], r[3], argb);
		}
	}

	/** The crosshair as filled rectangles {x1, y1, x2, y2} (exclusive ends). */
	List<int[]> shape(int cx, int cy) {
		List<int[]> out = new ArrayList<int[]>();
		int t = thickness.value();
		int s = size.value();
		int g = gap.value();
		int ox = cx - t / 2;
		int oy = cy - t / 2;
		String st = style.get();
		if ("dot".equals(st)) {
			int side = t + 1;
			int o = side / 2;
			out.add(new int[] {cx - o, cy - o, cx - o + side, cy - o + side});
			return out;
		}
		if ("cross".equals(st) || "t".equals(st)) {
			out.add(new int[] {ox + t + g, oy, ox + t + g + s, oy + t});
			out.add(new int[] {ox - g - s, oy, ox - g, oy + t});
			out.add(new int[] {ox, oy + t + g, ox + t, oy + t + g + s});
			if ("cross".equals(st)) {
				out.add(new int[] {ox, oy - g - s, ox + t, oy - g});
			}
		} else if ("x".equals(st)) {
			for (int i = g + 1; i <= g + s; i++) {
				out.add(new int[] {cx + i - t / 2, cy + i - t / 2, cx + i - t / 2 + t, cy + i - t / 2 + t});
				out.add(new int[] {cx - i - t / 2, cy + i - t / 2, cx - i - t / 2 + t, cy + i - t / 2 + t});
				out.add(new int[] {cx + i - t / 2, cy - i - t / 2, cx + i - t / 2 + t, cy - i - t / 2 + t});
				out.add(new int[] {cx - i - t / 2, cy - i - t / 2, cx - i - t / 2 + t, cy - i - t / 2 + t});
			}
		} else if ("circle".equals(st)) {
			double r = Math.min(MAX_RADIUS, g + s / 2.0 + 1);
			int reach = (int) Math.ceil(r + t);
			for (int dy = -reach; dy <= reach; dy++) {
				int runStart = Integer.MIN_VALUE;
				for (int dx = -reach; dx <= reach + 1; dx++) {
					double d = Math.sqrt(dx * dx + dy * dy);
					boolean in = dx <= reach && d >= r - t / 2.0 && d < r + t / 2.0;
					if (in && runStart == Integer.MIN_VALUE) {
						runStart = dx;
					} else if (!in && runStart != Integer.MIN_VALUE) {
						out.add(new int[] {cx + runStart, cy + dy, cx + dx, cy + dy + 1});
						runStart = Integer.MIN_VALUE;
					}
				}
			}
		}
		if (centerDot.on()) {
			out.add(new int[] {ox, oy, ox + t, oy + t});
		}
		return out;
	}
}

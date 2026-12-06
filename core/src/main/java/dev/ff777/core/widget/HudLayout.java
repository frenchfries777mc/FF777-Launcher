package dev.ff777.core.widget;

import dev.ff777.core.render.Canvas;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Computes where every enabled widget is drawn this frame: user positions first, automatic stacks for the rest. */
public final class HudLayout {
	public static final int MARGIN = 2;
	public static final int GAP = 2;

	private HudLayout() {
	}

	/** Returns {x, y, w, h} per visible widget, in draw order. Widgets with no size this frame are skipped. */
	public static Map<HudWidget, int[]> compute(List<HudWidget> widgets, Canvas canvas, HudContext ctx, int screenWidth, int screenHeight) {
		Map<HudWidget, int[]> out = new IdentityHashMap<HudWidget, int[]>();
		List<HudWidget> topLeft = new ArrayList<HudWidget>();
		List<HudWidget> rightCenter = new ArrayList<HudWidget>();
		Map<HudWidget, int[]> sizes = new IdentityHashMap<HudWidget, int[]>();

		for (HudWidget widget : widgets) {
			if (!widget.isEnabled()) {
				continue;
			}
			int w = widget.width(canvas, ctx);
			int h = widget.height(canvas, ctx);
			if (w <= 0 || h <= 0) {
				continue;
			}
			sizes.put(widget, new int[] {w, h});
			if (widget.hasCustomPosition()) {
				out.put(widget, new int[] {widget.x(screenWidth, w), widget.y(screenHeight, h), w, h});
			} else if (widget.anchor() == HudWidget.Anchor.RIGHT_CENTER) {
				rightCenter.add(widget);
			} else {
				topLeft.add(widget);
			}
		}

		int y = MARGIN;
		for (HudWidget widget : topLeft) {
			int[] size = sizes.get(widget);
			out.put(widget, new int[] {MARGIN, y, size[0], size[1]});
			y += size[1] + GAP;
		}

		int total = 0;
		for (HudWidget widget : rightCenter) {
			total += sizes.get(widget)[1] + GAP;
		}
		y = Math.max(MARGIN, (screenHeight - (total - GAP)) / 2);
		for (HudWidget widget : rightCenter) {
			int[] size = sizes.get(widget);
			out.put(widget, new int[] {screenWidth - MARGIN - size[0], y, size[0], size[1]});
			y += size[1] + GAP;
		}
		return out;
	}
}

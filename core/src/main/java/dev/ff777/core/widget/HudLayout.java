package dev.ff777.core.widget;

import dev.ff777.core.render.Canvas;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Computes where every enabled widget is drawn this frame: user positions first, automatic stacks for the rest.
 * Sizes are the widgets' sizes at the player's chosen scale.
 */
public final class HudLayout {
	public static final int MARGIN = 2;
	public static final int GAP = 2;
	/** Distance from the screen center to the first widget below the crosshair (clears the attack indicator). */
	public static final int CROSSHAIR_CLEARANCE = 22;

	private HudLayout() {
	}

	/** Returns {x, y, w, h} per visible widget, in draw order. Widgets with no size this frame are skipped. */
	public static Map<HudWidget, int[]> compute(List<HudWidget> widgets, Canvas canvas, HudContext ctx, int screenWidth, int screenHeight) {
		Map<HudWidget, int[]> out = new IdentityHashMap<HudWidget, int[]>();
		List<HudWidget> topLeft = new ArrayList<HudWidget>();
		List<HudWidget> rightCenter = new ArrayList<HudWidget>();
		List<HudWidget> topRight = new ArrayList<HudWidget>();
		List<HudWidget> belowCrosshair = new ArrayList<HudWidget>();
		List<HudWidget> topCenter = new ArrayList<HudWidget>();
		Map<HudWidget, int[]> sizes = new IdentityHashMap<HudWidget, int[]>();

		for (HudWidget widget : widgets) {
			if (!widget.isActive()) {
				continue;
			}
			int w = widget.scaled(widget.width(canvas, ctx));
			int h = widget.scaled(widget.height(canvas, ctx));
			if (w <= 0 || h <= 0) {
				continue;
			}
			sizes.put(widget, new int[] {w, h});
			if (widget.hasCustomPosition()) {
				out.put(widget, new int[] {widget.x(screenWidth, w), widget.y(screenHeight, h), w, h});
			} else if (widget.anchor() == HudWidget.Anchor.RIGHT_CENTER) {
				rightCenter.add(widget);
			} else if (widget.anchor() == HudWidget.Anchor.TOP_RIGHT) {
				topRight.add(widget);
			} else if (widget.anchor() == HudWidget.Anchor.BELOW_CROSSHAIR) {
				belowCrosshair.add(widget);
			} else if (widget.anchor() == HudWidget.Anchor.TOP_CENTER) {
				topCenter.add(widget);
			} else {
				topLeft.add(widget);
			}
		}

		// Top-left stack: when a widget would run off the bottom, start a new column to the right.
		int y = MARGIN;
		int columnX = MARGIN;
		int columnWidth = 0;
		for (HudWidget widget : topLeft) {
			int[] size = sizes.get(widget);
			if (y > MARGIN && y + size[1] > screenHeight - MARGIN) {
				columnX += columnWidth + GAP;
				columnWidth = 0;
				y = MARGIN;
			}
			out.put(widget, new int[] {columnX, y, size[0], size[1]});
			columnWidth = Math.max(columnWidth, size[0]);
			y += size[1] + GAP;
		}

		y = MARGIN;
		for (HudWidget widget : topRight) {
			int[] size = sizes.get(widget);
			out.put(widget, new int[] {screenWidth - MARGIN - size[0], y, size[0], size[1]});
			y += size[1] + GAP;
		}
		int topRightEnd = y;

		int total = 0;
		for (HudWidget widget : rightCenter) {
			total += sizes.get(widget)[1] + GAP;
		}
		// Centered on the right edge, but never on top of the top-right stack.
		y = Math.max(Math.max(MARGIN, (screenHeight - (total - GAP)) / 2), topRight.isEmpty() ? MARGIN : topRightEnd);
		for (HudWidget widget : rightCenter) {
			int[] size = sizes.get(widget);
			out.put(widget, new int[] {screenWidth - MARGIN - size[0], y, size[0], size[1]});
			y += size[1] + GAP;
		}

		y = MARGIN;
		for (HudWidget widget : topCenter) {
			int[] size = sizes.get(widget);
			out.put(widget, new int[] {(screenWidth - size[0]) / 2, y, size[0], size[1]});
			y += size[1] + GAP;
		}

		y = screenHeight / 2 + CROSSHAIR_CLEARANCE;
		for (HudWidget widget : belowCrosshair) {
			int[] size = sizes.get(widget);
			out.put(widget, new int[] {(screenWidth - size[0]) / 2, y, size[0], size[1]});
			y += size[1] + GAP;
		}
		return out;
	}
}

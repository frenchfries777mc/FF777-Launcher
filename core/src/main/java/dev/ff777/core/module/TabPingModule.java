package dev.ff777.core.module;

import dev.ff777.core.render.Canvas;

/** Shows each player's ping in the tab list as a number (the same value the vanilla bars are drawn from). */
public final class TabPingModule extends Module {
	/** Width of the vanilla ping icon in the tab list. */
	public static final int SLOT_WIDTH = 13;
	private static final float SCALE = 0.75f;

	public TabPingModule() {
		super("tabping", Category.UTILITY, true);
	}

	public static int color(int ms) {
		if (ms < 0) {
			return 0xFFAAAAAA;
		}
		if (ms < 80) {
			return 0xFF55FF55;
		}
		if (ms < 150) {
			return 0xFFFFFF55;
		}
		if (ms < 300) {
			return 0xFFFFAA00;
		}
		return 0xFFFF5555;
	}

	/**
	 * Draws the ping right-aligned so it ends at {@code right}, at row {@code y} (8 px high). Returns false when the
	 * module is off and the vanilla icon should be drawn.
	 */
	public boolean render(Canvas canvas, int right, int y, int ms) {
		if (!isActive()) {
			return false;
		}
		String text = ms < 0 ? "?" : String.valueOf(Math.min(9999, ms));
		int w = Math.round(canvas.textWidth(text) * SCALE);
		canvas.pushTransform(right - w - 1, y + 1, SCALE);
		try {
			canvas.text(text, 0, 0, color(ms), true);
		} finally {
			canvas.popTransform();
		}
		return true;
	}
}

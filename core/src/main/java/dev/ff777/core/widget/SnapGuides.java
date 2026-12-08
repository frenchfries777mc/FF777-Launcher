package dev.ff777.core.widget;

import java.util.List;

/**
 * Magnetic alignment for the HUD editor: a dragged box snaps to the screen edges and center lines, and to the edges
 * and centers of the other widgets (or right next to them, {@link HudLayout#GAP} apart). Pure geometry, no Minecraft.
 */
public final class SnapGuides {
	/** Where the box ends up and which guide lines to draw ({@code -1}: no guide on that axis). */
	public static final class Result {
		public final int x;
		public final int y;
		public final int guideX;
		public final int guideY;

		Result(int x, int y, int guideX, int guideY) {
			this.x = x;
			this.y = y;
			this.guideX = guideX;
			this.guideY = guideY;
		}
	}

	private SnapGuides() {
	}

	/**
	 * Snaps a box at ({@code x}, {@code y}) of {@code w} x {@code h}. {@code others} holds {x, y, w, h} of the boxes
	 * it may align with. Each axis snaps on its own to the closest line within {@code threshold} pixels.
	 * The result always stays on screen.
	 */
	public static Result snap(int x, int y, int w, int h, List<int[]> others, int screenW, int screenH, int threshold) {
		Axis ax = new Axis(x, threshold);
		ax.offer(HudLayout.MARGIN, HudLayout.MARGIN);
		ax.offer(screenW - HudLayout.MARGIN - w, screenW - HudLayout.MARGIN);
		ax.offer(screenW / 2 - w / 2, screenW / 2);
		Axis ay = new Axis(y, threshold);
		ay.offer(HudLayout.MARGIN, HudLayout.MARGIN);
		ay.offer(screenH - HudLayout.MARGIN - h, screenH - HudLayout.MARGIN);
		ay.offer(screenH / 2 - h / 2, screenH / 2);

		for (int[] o : others) {
			int left = o[0];
			int right = o[0] + o[2];
			int top = o[1];
			int bottom = o[1] + o[3];
			ax.offer(left, left);                                // left edges line up
			ax.offer(right - w, right);                          // right edges line up
			ax.offer(left + o[2] / 2 - w / 2, left + o[2] / 2);  // centers line up
			ax.offer(right + HudLayout.GAP, right);              // just to the right of it
			ax.offer(left - HudLayout.GAP - w, left);            // just to the left of it
			ay.offer(top, top);
			ay.offer(bottom - h, bottom);
			ay.offer(top + o[3] / 2 - h / 2, top + o[3] / 2);
			ay.offer(bottom + HudLayout.GAP, bottom);            // just below it
			ay.offer(top - HudLayout.GAP - h, top);              // just above it
		}

		int nx = clamp(ax.value, 0, Math.max(0, screenW - w));
		int ny = clamp(ay.value, 0, Math.max(0, screenH - h));
		return new Result(nx, ny, nx == ax.value ? ax.guide : -1, ny == ay.value ? ay.guide : -1);
	}

	private static int clamp(int v, int min, int max) {
		return Math.max(min, Math.min(max, v));
	}

	/** The best candidate so far on one axis. */
	private static final class Axis {
		private final int start;
		private int best;
		int value;
		int guide = -1;

		Axis(int start, int threshold) {
			this.start = start;
			this.value = start;
			this.best = threshold + 1;
		}

		void offer(int candidate, int guideLine) {
			int distance = Math.abs(candidate - start);
			if (distance < best) {
				best = distance;
				value = candidate;
				guide = guideLine;
			}
		}
	}
}

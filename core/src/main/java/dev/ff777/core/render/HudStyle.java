package dev.ff777.core.render;

/**
 * Look shared by every HUD widget: panel and key colors, label and value colors, text shadow, rounded
 * corners and border. Set by {@code HudStyleModule}; until then (and in tests) it matches {@link Theme}.
 * Only read and written on the render/client thread.
 */
public final class HudStyle {
	private static int panel = Theme.HUD_PANEL;
	private static int key = Theme.HUD_KEY;
	private static int keyPressed = Theme.HUD_KEY_PRESSED;
	private static int label = Theme.HUD_LABEL;
	private static int value = Theme.HUD_VALUE;
	private static int keyText = Theme.WHITE;
	private static int keyTextPressed = Theme.INK;
	private static int border;
	private static boolean shadow;
	private static boolean rounded;

	private HudStyle() {
	}

	/** Replaces the whole style at once. {@code border} 0 means no border. */
	public static void set(int panel, int key, int keyPressed, int label, int value, int keyText, int keyTextPressed,
			int border, boolean shadow, boolean rounded) {
		HudStyle.panel = panel;
		HudStyle.key = key;
		HudStyle.keyPressed = keyPressed;
		HudStyle.label = label;
		HudStyle.value = value;
		HudStyle.keyText = keyText;
		HudStyle.keyTextPressed = keyTextPressed;
		HudStyle.border = border;
		HudStyle.shadow = shadow;
		HudStyle.rounded = rounded;
	}

	/** Back to the FF777 default look. */
	public static void reset() {
		set(Theme.HUD_PANEL, Theme.HUD_KEY, Theme.HUD_KEY_PRESSED, Theme.HUD_LABEL, Theme.HUD_VALUE, Theme.WHITE, Theme.INK, 0, false, false);
	}

	public static int panel() {
		return panel;
	}

	public static int key() {
		return key;
	}

	public static int keyPressed() {
		return keyPressed;
	}

	public static int label() {
		return label;
	}

	public static int value() {
		return value;
	}

	public static int keyText(boolean down) {
		return down ? keyTextPressed : keyText;
	}

	public static boolean shadow() {
		return shadow;
	}

	public static boolean rounded() {
		return rounded;
	}

	public static int border() {
		return border;
	}

	/** Draws a widget background in the panel color. */
	public static void panel(Canvas canvas, int x, int y, int w, int h) {
		box(canvas, x, y, w, h, panel);
	}

	/** Draws a background box in {@code argb} with the current corners and border. */
	public static void box(Canvas canvas, int x, int y, int w, int h, int argb) {
		if (w <= 0 || h <= 0) {
			return;
		}
		boolean round = rounded && w >= 4 && h >= 4;
		if ((argb >>> 24) != 0) {
			if (round) {
				canvas.fill(x + 1, y, x + w - 1, y + 1, argb);
				canvas.fill(x, y + 1, x + w, y + h - 1, argb);
				canvas.fill(x + 1, y + h - 1, x + w - 1, y + h, argb);
			} else {
				canvas.fill(x, y, x + w, y + h, argb);
			}
		}
		if ((border >>> 24) != 0) {
			if (round) {
				canvas.fill(x + 1, y, x + w - 1, y + 1, border);
				canvas.fill(x + 1, y + h - 1, x + w - 1, y + h, border);
				canvas.fill(x, y + 1, x + 1, y + h - 1, border);
				canvas.fill(x + w - 1, y + 1, x + w, y + h - 1, border);
			} else {
				canvas.outline(x, y, w, h, border);
			}
		}
	}
}

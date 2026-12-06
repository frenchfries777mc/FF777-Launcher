package dev.ff777.core.render;

/**
 * FF777 design tokens (docs/PLAN.md §3): white primary, blue secondary, gold accent.
 * Gold is never used as text color on white (contrast ~2:1); use it for fills, borders and icons.
 */
public final class Theme {
	public static final int WHITE = 0xFFFFFFFF;
	public static final int WHITE_1 = 0xFFF4F7FB;
	public static final int LINE = 0xFFE2E8F0;
	public static final int INK = 0xFF0F172A;
	public static final int INK_MUTED = 0xFF64748B;

	public static final int BLUE_300 = 0xFF93B4FF;
	public static final int BLUE_500 = 0xFF2563EB;
	public static final int BLUE_700 = 0xFF1D4ED8;
	public static final int BLUE_900 = 0xFF0B1B3F;

	public static final int GOLD_300 = 0xFFFFD25A;
	public static final int GOLD_500 = 0xFFE0A100;

	public static final int DANGER = 0xFFDC2626;
	public static final int SUCCESS = 0xFF16A34A;

	// In-game HUD: white text on a translucent navy panel so it stays readable on bright scenes.
	public static final int HUD_PANEL = withAlpha(BLUE_900, 0x99);
	public static final int HUD_KEY = withAlpha(BLUE_900, 0x88);
	public static final int HUD_KEY_PRESSED = withAlpha(WHITE, 0xE6);
	public static final int HUD_LABEL = BLUE_300;
	public static final int HUD_VALUE = WHITE;

	private Theme() {
	}

	public static int withAlpha(int argb, int alpha) {
		return (alpha & 0xFF) << 24 | (argb & 0x00FFFFFF);
	}

	/** Linear blend between two ARGB colors, {@code t} in [0, 1]. */
	public static int mix(int from, int to, float t) {
		t = Math.max(0f, Math.min(1f, t));
		int a = Math.round(((from >>> 24) & 0xFF) + (((to >>> 24) & 0xFF) - ((from >>> 24) & 0xFF)) * t);
		int r = Math.round(((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * t);
		int g = Math.round(((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * t);
		int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
		return a << 24 | r << 16 | g << 8 | b;
	}
}

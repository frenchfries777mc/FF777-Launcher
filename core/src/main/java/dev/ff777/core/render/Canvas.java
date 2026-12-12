package dev.ff777.core.render;

/**
 * Minimal drawing surface implemented by each Minecraft version adapter.
 * Coordinates are GUI-scaled pixels; colors are ARGB (alpha must be set).
 */
public interface Canvas {
	void fill(int x1, int y1, int x2, int y2, int argb);

	void text(String text, int x, int y, int argb, boolean shadow);

	int textWidth(String text);

	int lineHeight();

	/** Draws a 16x16 item icon. {@code itemHandle} is the version's own item stack object. */
	void item(Object itemHandle, int x, int y);

	/** Like {@link #item}, plus the game's own stack count and durability bar on top of the icon. */
	default void itemWithCount(Object itemHandle, int x, int y) {
		item(itemHandle, x, y);
	}

	/**
	 * Draws a status effect icon at {@code size} x {@code size}. {@code effectHandle} is the version's own effect
	 * object from {@code EffectInfo#handle}. Versions without effect icons draw nothing.
	 */
	default void effectIcon(Object effectHandle, int x, int y, int size) {
	}

	/**
	 * Draws a PNG file scaled into the given box (screenshot preview). Returns false when this version cannot draw
	 * images; the caller then draws a placeholder.
	 */
	default boolean image(java.io.File file, int x, int y, int w, int h) {
		return false;
	}

	/**
	 * Until {@link #popTransform()}, everything drawn is moved so that (0, 0) lands on ({@code x}, {@code y}) and is
	 * scaled by {@code scale} (HUD widget sizes). Calls nest.
	 */
	void pushTransform(int x, int y, float scale);

	void popTransform();

	int width();

	/** Restricts drawing to the given rectangle until {@link #disableClip()}. */
	void enableClip(int x1, int y1, int x2, int y2);

	void disableClip();

	int height();

	default void rect(int x, int y, int w, int h, int argb) {
		fill(x, y, x + w, y + h, argb);
	}

	default void outline(int x, int y, int w, int h, int argb) {
		fill(x, y, x + w, y + 1, argb);
		fill(x, y + h - 1, x + w, y + h, argb);
		fill(x, y + 1, x + 1, y + h - 1, argb);
		fill(x + w - 1, y + 1, x + w, y + h - 1, argb);
	}

	default void centeredText(String text, int centerX, int y, int argb, boolean shadow) {
		text(text, centerX - textWidth(text) / 2, y, argb, shadow);
	}

	/** Trims {@code text} with an ellipsis so it fits into {@code maxWidth}. */
	default String fit(String text, int maxWidth) {
		if (textWidth(text) <= maxWidth) {
			return text;
		}
		String ellipsis = "...";
		int end = text.length();
		while (end > 0 && textWidth(text.substring(0, end) + ellipsis) > maxWidth) {
			end--;
		}
		return text.substring(0, end) + ellipsis;
	}
}

package dev.ff777.core.ui;

import dev.ff777.core.render.Canvas;
import dev.ff777.core.render.Theme;

public final class UiButton {
	public enum Style {
		/** Blue fill, white text: the default action. */
		PRIMARY,
		/** Gold fill, dark text: the highlighted action. */
		ACCENT,
		/** White with a border: secondary actions. */
		GHOST
	}

	public int x;
	public int y;
	public int width;
	public int height;
	public String label;
	private final Style style;
	private final Runnable action;

	public UiButton(String label, Style style, Runnable action) {
		this.label = label;
		this.style = style;
		this.action = action;
	}

	public UiButton bounds(int x, int y, int width, int height) {
		this.x = x;
		this.y = y;
		this.width = width;
		this.height = height;
		return this;
	}

	public boolean contains(double mx, double my) {
		return mx >= x && mx < x + width && my >= y && my < y + height;
	}

	public boolean click(double mx, double my) {
		if (contains(mx, my)) {
			action.run();
			return true;
		}
		return false;
	}

	public void render(Canvas canvas, int mx, int my) {
		boolean hover = contains(mx, my);
		int fill;
		int text;
		switch (style) {
			case ACCENT:
				fill = hover ? Theme.GOLD_300 : Theme.GOLD_500;
				text = Theme.INK;
				break;
			case GHOST:
				fill = hover ? Theme.WHITE_1 : Theme.WHITE;
				text = Theme.INK;
				break;
			default:
				fill = hover ? Theme.BLUE_700 : Theme.BLUE_500;
				text = Theme.WHITE;
				break;
		}
		canvas.rect(x, y, width, height, fill);
		if (style == Style.GHOST) {
			canvas.outline(x, y, width, height, hover ? Theme.BLUE_300 : Theme.LINE);
		}
		canvas.centeredText(canvas.fit(label, width - 8), x + width / 2, y + (height - canvas.lineHeight()) / 2 + 1, text, false);
	}
}

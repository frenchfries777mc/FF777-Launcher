package dev.ff777.core.widget;

import dev.ff777.core.game.GameKey;
import dev.ff777.core.input.ClickTracker;
import dev.ff777.core.module.Category;
import dev.ff777.core.render.Canvas;
import dev.ff777.core.render.HudStyle;
import dev.ff777.core.render.Theme;

/**
 * Classic keystrokes layout:
 * <pre>
 *      [W]
 *  [A] [S] [D]
 *  [LMB] [RMB]
 *  [ space  ]
 * </pre>
 */
public final class KeystrokesWidget extends HudWidget {
	private static final int KEY = 22;
	private static final int GAP = 2;
	private static final int SPACE_HEIGHT = 12;
	private static final int WIDTH = KEY * 3 + GAP * 2;
	private static final int HEIGHT = KEY * 3 + GAP * 3 + SPACE_HEIGHT;

	public KeystrokesWidget() {
		super("keystrokes", Category.HUD, true, Anchor.TOP_LEFT);
	}

	@Override
	public int width(Canvas canvas, HudContext ctx) {
		return WIDTH;
	}

	@Override
	public int height(Canvas canvas, HudContext ctx) {
		return HEIGHT;
	}

	@Override
	public void render(Canvas canvas, HudContext ctx, int x, int y) {
		key(canvas, ctx, GameKey.FORWARD, "W", x + KEY + GAP, y);
		int row2 = y + KEY + GAP;
		key(canvas, ctx, GameKey.LEFT, "A", x, row2);
		key(canvas, ctx, GameKey.BACK, "S", x + KEY + GAP, row2);
		key(canvas, ctx, GameKey.RIGHT, "D", x + (KEY + GAP) * 2, row2);

		int row3 = row2 + KEY + GAP;
		int mouseWidth = (WIDTH - GAP) / 2;
		mouse(canvas, ctx, GameKey.ATTACK, "LMB", ClickTracker.LEFT, x, row3, mouseWidth);
		mouse(canvas, ctx, GameKey.USE, "RMB", ClickTracker.RIGHT, x + WIDTH - mouseWidth, row3, mouseWidth);

		int row4 = row3 + KEY + GAP;
		boolean jump = pressed(ctx, GameKey.JUMP);
		HudStyle.box(canvas, x, row4, WIDTH, SPACE_HEIGHT, jump ? HudStyle.keyPressed() : HudStyle.key());
		canvas.rect(x + 18, row4 + SPACE_HEIGHT / 2, WIDTH - 36, 1, HudStyle.keyText(jump));
	}

	private static boolean pressed(HudContext ctx, GameKey key) {
		return !ctx.sample() && ctx.game.keyDown(key);
	}

	private static void key(Canvas canvas, HudContext ctx, GameKey key, String sampleLabel, int x, int y) {
		boolean down = pressed(ctx, key);
		HudStyle.box(canvas, x, y, KEY, KEY, down ? HudStyle.keyPressed() : HudStyle.key());
		String label = ctx.sample() ? sampleLabel : shorten(ctx.game.keyLabel(key));
		canvas.centeredText(label, x + KEY / 2, y + (KEY - canvas.lineHeight()) / 2 + 1, HudStyle.keyText(down), HudStyle.shadow());
	}

	private static void mouse(Canvas canvas, HudContext ctx, GameKey key, String label, int button, int x, int y, int width) {
		boolean down = pressed(ctx, key);
		HudStyle.box(canvas, x, y, width, KEY, down ? HudStyle.keyPressed() : HudStyle.key());
		int center = x + width / 2;
		canvas.centeredText(label, center, y + 3, HudStyle.keyText(down), HudStyle.shadow());
		String cps = ctx.clicks.cps(button, ctx.nowNanos) + " CPS";
		canvas.centeredText(cps, center, y + 12, down ? Theme.INK_MUTED : HudStyle.label(), HudStyle.shadow());
	}

	static String shorten(String label) {
		if (label == null || label.isEmpty()) {
			return "?";
		}
		String trimmed = label.trim();
		return trimmed.length() <= 3 ? trimmed.toUpperCase() : trimmed.substring(0, 3).toUpperCase();
	}
}

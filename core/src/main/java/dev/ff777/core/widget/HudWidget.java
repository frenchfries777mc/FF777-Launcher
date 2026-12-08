package dev.ff777.core.widget;

import com.google.gson.JsonObject;
import dev.ff777.core.module.Category;
import dev.ff777.core.module.Module;
import dev.ff777.core.render.Canvas;

/**
 * A module drawn on the HUD.
 * <p>Until the user moves it, a widget is placed automatically by {@link HudLayout} next to the others
 * sharing its {@link Anchor}, so defaults never overlap on any screen size. Once moved, its position is
 * stored relative to the free space on screen ({@code x = relX * (screenWidth - width)}), so it survives
 * resolution and GUI-scale changes and widgets placed against an edge stay against that edge.
 */
public abstract class HudWidget extends Module {
	/** Where a widget goes before the user moves it. */
	public enum Anchor {
		/** Stacked downwards from the top-left corner, in registration order. */
		TOP_LEFT,
		/** Stacked downwards, vertically centered on the right edge. */
		RIGHT_CENTER,
		/** Stacked downwards from the top-right corner (where vanilla shows status effects). */
		TOP_RIGHT,
		/** Centered horizontally, stacked downwards starting a little below the crosshair. */
		BELOW_CROSSHAIR
	}

	/** Smallest and largest size the player can give a widget, and the step of one mouse-wheel notch. */
	public static final float MIN_SCALE = 0.5f;
	public static final float MAX_SCALE = 2.0f;
	public static final float SCALE_STEP = 0.1f;

	private final Anchor anchor;
	private float scale = 1f;
	private boolean customPosition;
	private float relX;
	private float relY;

	protected HudWidget(String id, Category category, boolean enabledByDefault, Anchor anchor) {
		super(id, category, enabledByDefault);
		this.anchor = anchor;
	}

	public final Anchor anchor() {
		return anchor;
	}

	/** True once the user has placed the widget themselves. */
	public final boolean hasCustomPosition() {
		return customPosition;
	}

	public abstract int width(Canvas canvas, HudContext ctx);

	public abstract int height(Canvas canvas, HudContext ctx);

	/** Draws the widget at its natural size with its top-left corner at (x, y). Use {@link #renderAt} to draw it. */
	public abstract void render(Canvas canvas, HudContext ctx, int x, int y);

	/** Draws the widget at (x, y) at the player's chosen size. */
	public final void renderAt(Canvas canvas, HudContext ctx, int x, int y) {
		if (scale == 1f) {
			render(canvas, ctx, x, y);
			return;
		}
		canvas.pushTransform(x, y, scale);
		try {
			render(canvas, ctx, 0, 0);
		} finally {
			canvas.popTransform();
		}
	}

	/** Size multiplier chosen by the player, {@link #MIN_SCALE} to {@link #MAX_SCALE}. */
	public final float scale() {
		return scale;
	}

	/** Sets the size, rounded to whole {@link #SCALE_STEP}s and kept in range. */
	public final void setScale(float value) {
		if (Float.isNaN(value)) {
			value = 1f;
		}
		float rounded = Math.round(value / SCALE_STEP) * SCALE_STEP;
		scale = Math.round(Math.max(MIN_SCALE, Math.min(MAX_SCALE, rounded)) * 100f) / 100f;
	}

	/** A natural width or height at the chosen size, rounded up so nothing is cut off. */
	public final int scaled(int size) {
		return scale == 1f ? size : (int) Math.ceil(size * scale - 1e-4);
	}

	public final int x(int screenWidth, int width) {
		return Math.round(relX * Math.max(0, screenWidth - width));
	}

	public final int y(int screenHeight, int height) {
		return Math.round(relY * Math.max(0, screenHeight - height));
	}

	public final float relX() {
		return relX;
	}

	public final float relY() {
		return relY;
	}

	/** Moves the widget so its top-left corner is at (px, py), clamped to the screen. */
	public final void moveTo(int px, int py, int screenWidth, int screenHeight, int width, int height) {
		int freeX = Math.max(0, screenWidth - width);
		int freeY = Math.max(0, screenHeight - height);
		relX = freeX == 0 ? 0f : clamp01(px / (float) freeX);
		relY = freeY == 0 ? 0f : clamp01(py / (float) freeY);
		customPosition = true;
	}

	/** Puts back a position saved earlier with {@link #hasCustomPosition()}, {@link #relX()} and {@link #relY()} (undo). */
	public final void restorePosition(boolean custom, float relX, float relY) {
		this.customPosition = custom;
		this.relX = custom ? clamp01(relX) : 0f;
		this.relY = custom ? clamp01(relY) : 0f;
	}

	/** Returns the widget to automatic placement. */
	public final void resetPosition() {
		customPosition = false;
		relX = 0f;
		relY = 0f;
	}

	@Override
	public void reset() {
		super.reset();
		resetPosition();
		scale = 1f;
	}

	@Override
	public void save(JsonObject json) {
		super.save(json);
		if (customPosition) {
			json.addProperty("x", relX);
			json.addProperty("y", relY);
		}
		if (scale != 1f) {
			json.addProperty("scale", scale);
		}
	}

	@Override
	public void load(JsonObject json) {
		super.load(json);
		if (json.has("x") && json.get("x").isJsonPrimitive() && json.has("y") && json.get("y").isJsonPrimitive()) {
			relX = clamp01(json.get("x").getAsFloat());
			relY = clamp01(json.get("y").getAsFloat());
			customPosition = true;
		}
		if (json.has("scale") && json.get("scale").isJsonPrimitive()) {
			try {
				setScale(json.get("scale").getAsFloat());
			} catch (RuntimeException e) {
				scale = 1f;
			}
		} else {
			scale = 1f;
		}
	}

	private static float clamp01(float v) {
		if (Float.isNaN(v)) {
			return 0f;
		}
		return Math.max(0f, Math.min(1f, v));
	}
}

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
		BELOW_CROSSHAIR,
		/** Centered horizontally, stacked downwards from the top edge (below the boss bars' usual spot is up to the player). */
		TOP_CENTER
	}

	/**
	 * Which edge stays put when the widget's content gets wider or narrower (FPS 99 to 100, longer coordinates).
	 * {@link #AUTO} picks it from where the widget sits: left third, middle or right third of the screen.
	 */
	public enum Align {
		AUTO, LEFT, CENTER, RIGHT;

		public Align next() {
			return values()[(ordinal() + 1) % values().length];
		}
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
	/** Size when the widget was placed; the aligned edge of that box stays where it was. 0 = not known. */
	private int refWidth;
	private int refHeight;
	private Align align = Align.AUTO;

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
		int ref = refWidth > 0 ? refWidth : width;
		int base = Math.round(relX * Math.max(0, screenWidth - ref));
		Align a = effectiveAlign();
		int x = a == Align.RIGHT ? base + ref - width : a == Align.CENTER ? base + (ref - width) / 2 : base;
		return clamp(x, 0, Math.max(0, screenWidth - width));
	}

	public final int y(int screenHeight, int height) {
		int ref = refHeight > 0 ? refHeight : height;
		int base = Math.round(relY * Math.max(0, screenHeight - ref));
		int y = relY > 0.66f ? base + ref - height : relY >= 0.34f ? base + (ref - height) / 2 : base;
		return clamp(y, 0, Math.max(0, screenHeight - height));
	}

	public final Align align() {
		return align;
	}

	public final void setAlign(Align align) {
		this.align = align == null ? Align.AUTO : align;
	}

	/** The alignment in use: {@link Align#AUTO} resolved from the widget's horizontal position. */
	public final Align effectiveAlign() {
		if (align != Align.AUTO) {
			return align;
		}
		if (!customPosition) {
			return anchor == Anchor.TOP_LEFT ? Align.LEFT
				: anchor == Anchor.BELOW_CROSSHAIR || anchor == Anchor.TOP_CENTER ? Align.CENTER : Align.RIGHT;
		}
		return relX < 0.34f ? Align.LEFT : relX > 0.66f ? Align.RIGHT : Align.CENTER;
	}

	public final int refWidth() {
		return refWidth;
	}

	public final int refHeight() {
		return refHeight;
	}

	private static int clamp(int v, int min, int max) {
		return Math.max(min, Math.min(max, v));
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
		refWidth = Math.max(0, width);
		refHeight = Math.max(0, height);
		customPosition = true;
	}

	/** Puts back a position saved earlier with {@link #hasCustomPosition()}, {@link #relX()} and {@link #relY()} (undo). */
	public final void restorePosition(boolean custom, float relX, float relY) {
		restorePosition(custom, relX, relY, refWidth, refHeight);
	}

	public final void restorePosition(boolean custom, float relX, float relY, int refWidth, int refHeight) {
		this.customPosition = custom;
		this.relX = custom ? clamp01(relX) : 0f;
		this.relY = custom ? clamp01(relY) : 0f;
		this.refWidth = custom ? Math.max(0, refWidth) : 0;
		this.refHeight = custom ? Math.max(0, refHeight) : 0;
	}

	/** Returns the widget to automatic placement. */
	public final void resetPosition() {
		customPosition = false;
		relX = 0f;
		relY = 0f;
		refWidth = 0;
		refHeight = 0;
	}

	@Override
	public void reset() {
		super.reset();
		resetPosition();
		scale = 1f;
		align = Align.AUTO;
	}

	@Override
	public void save(JsonObject json) {
		super.save(json);
		writePlacement(json);
	}

	@Override
	public void load(JsonObject json) {
		super.load(json);
		readPlacement(json);
	}

	/** On/off, position, size and alignment only (no settings): what a HUD layout profile and undo keep. */
	public final JsonObject saveLayout() {
		JsonObject json = new JsonObject();
		json.addProperty("enabled", isEnabled());
		writePlacement(json);
		return json;
	}

	/** Applies what {@link #saveLayout()} stored; anything missing goes back to automatic placement. */
	public final void loadLayout(JsonObject json) {
		if (json.has("enabled") && json.get("enabled").isJsonPrimitive()) {
			setEnabled(json.get("enabled").getAsBoolean());
		}
		readPlacement(json);
	}

	private void writePlacement(JsonObject json) {
		if (customPosition) {
			json.addProperty("x", relX);
			json.addProperty("y", relY);
			if (refWidth > 0 && refHeight > 0) {
				json.addProperty("w", refWidth);
				json.addProperty("h", refHeight);
			}
		}
		if (align != Align.AUTO) {
			json.addProperty("align", align.name().toLowerCase(java.util.Locale.ROOT));
		}
		if (scale != 1f) {
			json.addProperty("scale", scale);
		}
	}

	private void readPlacement(JsonObject json) {
		if (json.has("x") && json.get("x").isJsonPrimitive() && json.has("y") && json.get("y").isJsonPrimitive()) {
			relX = clamp01(json.get("x").getAsFloat());
			relY = clamp01(json.get("y").getAsFloat());
			customPosition = true;
			refWidth = readInt(json, "w");
			refHeight = readInt(json, "h");
		} else {
			resetPosition();
		}
		align = Align.AUTO;
		if (json.has("align") && json.get("align").isJsonPrimitive()) {
			for (Align a : Align.values()) {
				if (a.name().equalsIgnoreCase(json.get("align").getAsString())) {
					align = a;
				}
			}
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

	private static int readInt(JsonObject json, String key) {
		try {
			return json.has(key) && json.get(key).isJsonPrimitive() ? Math.max(0, Math.min(10000, json.get(key).getAsInt())) : 0;
		} catch (RuntimeException e) {
			return 0;
		}
	}

	private static float clamp01(float v) {
		if (Float.isNaN(v)) {
			return 0f;
		}
		return Math.max(0f, Math.min(1f, v));
	}
}

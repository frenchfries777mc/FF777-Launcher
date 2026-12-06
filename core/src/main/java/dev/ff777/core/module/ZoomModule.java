package dev.ff777.core.module;

import com.google.gson.JsonObject;

/**
 * Hold-to-zoom with scroll adjustment and frame-rate independent smoothing.
 * The version adapter multiplies the game's FOV by {@link #fovMultiplier(long)} every frame.
 */
public final class ZoomModule extends Module {
	public static final float MIN_LEVEL = 1.5f;
	public static final float MAX_LEVEL = 50f;
	public static final float DEFAULT_LEVEL = 4f;
	private static final float SCROLL_STEP = 1.25f;
	private static final float SMOOTHING_PER_SECOND = 14f;

	private float level = DEFAULT_LEVEL;
	private float current = 1f;
	private long lastNanos = -1;
	private boolean held;
	private boolean smoothCamera = true;

	public ZoomModule() {
		super("zoom", Category.UTILITY, true);
	}

	/** Called by the adapter with the raw key state; ignored while the module is disabled. */
	public void setHeld(boolean keyDown) {
		boolean next = isEnabled() && keyDown;
		if (held && !next) {
			level = DEFAULT_LEVEL;
		}
		held = next;
	}

	public boolean isZooming() {
		return held;
	}

	public float level() {
		return level;
	}

	public boolean smoothCamera() {
		return smoothCamera;
	}

	public void setSmoothCamera(boolean smoothCamera) {
		this.smoothCamera = smoothCamera;
	}

	/** Returns true when the scroll was used for zooming and must not reach the game. */
	public boolean onScroll(double amount) {
		if (!held || amount == 0) {
			return false;
		}
		level = clamp(amount > 0 ? level * SCROLL_STEP : level / SCROLL_STEP, MIN_LEVEL, MAX_LEVEL);
		return true;
	}

	public float fovMultiplier(long nowNanos) {
		float target = held ? 1f / level : 1f;
		if (lastNanos < 0) {
			lastNanos = nowNanos;
		}
		float dt = clamp((nowNanos - lastNanos) / 1_000_000_000f, 0f, 0.1f);
		lastNanos = nowNanos;
		current += (target - current) * (1f - (float) Math.exp(-dt * SMOOTHING_PER_SECOND));
		if (Math.abs(current - target) < 0.0005f) {
			current = target;
		}
		return current;
	}

	@Override
	protected void onDisable() {
		held = false;
	}

	@Override
	public void reset() {
		super.reset();
		smoothCamera = true;
	}

	@Override
	public void save(JsonObject json) {
		super.save(json);
		json.addProperty("smoothCamera", smoothCamera);
	}

	@Override
	public void load(JsonObject json) {
		super.load(json);
		if (json.has("smoothCamera") && json.get("smoothCamera").isJsonPrimitive()) {
			smoothCamera = json.get("smoothCamera").getAsBoolean();
		}
	}

	private static float clamp(float v, float min, float max) {
		return Math.max(min, Math.min(max, v));
	}
}

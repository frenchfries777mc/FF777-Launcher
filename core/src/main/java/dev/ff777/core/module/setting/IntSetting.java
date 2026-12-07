package dev.ff777.core.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** A whole number in [min, max], shown as a slider. */
public final class IntSetting extends Setting<Integer> {
	/** Turns the value into the text shown next to the slider. */
	public interface Format {
		String format(int value);
	}

	private final int min;
	private final int max;
	private Format format;

	public IntSetting(String id, int defaultValue, int min, int max) {
		super(id, defaultValue);
		if (min > max || defaultValue < min || defaultValue > max) {
			throw new IllegalArgumentException(id + ": default " + defaultValue + " not in [" + min + ", " + max + "]");
		}
		this.min = min;
		this.max = max;
	}

	public IntSetting format(Format format) {
		this.format = format;
		return this;
	}

	public int min() {
		return min;
	}

	public int max() {
		return max;
	}

	public int value() {
		return get();
	}

	public String display() {
		return format == null ? String.valueOf(get()) : format.format(get());
	}

	/** Position of the value on the slider in [0, 1]. */
	public float fraction() {
		return max == min ? 0f : (get() - min) / (float) (max - min);
	}

	public void setFraction(float fraction) {
		set(min + Math.round(Math.max(0f, Math.min(1f, fraction)) * (max - min)));
	}

	@Override
	protected Integer sanitize(Integer value) {
		return Math.max(min, Math.min(max, value));
	}

	@Override
	public JsonElement toJson() {
		return new JsonPrimitive(get());
	}

	@Override
	public void fromJson(JsonElement json) {
		if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isNumber()) {
			double d = json.getAsDouble();
			if (!Double.isNaN(d) && !Double.isInfinite(d)) {
				set((int) Math.round(Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, d))));
			}
		}
	}
}

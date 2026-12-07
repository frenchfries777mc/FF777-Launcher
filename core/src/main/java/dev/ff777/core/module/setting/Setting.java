package dev.ff777.core.module.setting;

import com.google.gson.JsonElement;

/**
 * One user-adjustable option of a module. Values are always kept valid: whatever comes from the
 * config file or the UI is clamped or replaced by the default, so a bad edit never breaks a module.
 */
public abstract class Setting<T> {
	private final String id;
	private final T defaultValue;
	private T value;
	private Visibility visibility;

	/** Hides a setting that only matters when another one has a certain value. */
	public interface Visibility {
		boolean visible();
	}

	protected Setting(String id, T defaultValue) {
		this.id = id;
		this.defaultValue = defaultValue;
		this.value = defaultValue;
	}

	public final String id() {
		return id;
	}

	public final T get() {
		return value;
	}

	public final T defaultValue() {
		return defaultValue;
	}

	public final void set(T value) {
		this.value = value == null ? defaultValue : sanitize(value);
	}

	public final void reset() {
		value = defaultValue;
	}

	/** Returns a valid value close to {@code value} (or the default). */
	protected T sanitize(T value) {
		return value;
	}

	@SuppressWarnings("unchecked")
	public final <S extends Setting<T>> S visibleWhen(Visibility visibility) {
		this.visibility = visibility;
		return (S) this;
	}

	public final boolean visible() {
		return visibility == null || visibility.visible();
	}

	/** Translation key of the label: {@code module.<module>.<setting>}, falling back to {@code setting.<setting>}. */
	public final String labelKey(String moduleId) {
		return "module." + moduleId + "." + id;
	}

	public final String fallbackLabelKey() {
		return "setting." + id;
	}

	public abstract JsonElement toJson();

	/** Reads a stored value; anything unreadable leaves the current value untouched. */
	public abstract void fromJson(JsonElement json);
}

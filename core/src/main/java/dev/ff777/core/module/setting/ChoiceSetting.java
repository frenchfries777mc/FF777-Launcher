package dev.ff777.core.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** One of a fixed list of options, stored by name so the order may change between versions. */
public final class ChoiceSetting extends Setting<String> {
	private final List<String> options;

	public ChoiceSetting(String id, String defaultValue, String... options) {
		super(id, defaultValue);
		this.options = Collections.unmodifiableList(Arrays.asList(options));
		if (!this.options.contains(defaultValue)) {
			throw new IllegalArgumentException(id + ": default " + defaultValue + " is not an option");
		}
	}

	public List<String> options() {
		return options;
	}

	public boolean is(String option) {
		return get().equals(option);
	}

	/** Moves to the next (or previous) option, wrapping around. */
	public void cycle(int direction) {
		int i = options.indexOf(get());
		int n = options.size();
		set(options.get(((i + direction) % n + n) % n));
	}

	/** Translation key of an option: {@code module.<module>.<setting>.<option>}. */
	public String optionKey(String moduleId, String option) {
		return labelKey(moduleId) + "." + option;
	}

	@Override
	protected String sanitize(String value) {
		return options.contains(value) ? value : defaultValue();
	}

	@Override
	public JsonElement toJson() {
		return new JsonPrimitive(get());
	}

	@Override
	public void fromJson(JsonElement json) {
		if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
			set(json.getAsString());
		}
	}
}

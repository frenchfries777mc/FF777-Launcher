package dev.ff777.core.module;

import com.google.gson.JsonObject;

/** A feature that can be switched on and off and persists its settings. */
public abstract class Module {
	private final String id;
	private final Category category;
	private final boolean enabledByDefault;
	private boolean enabled;

	protected Module(String id, Category category, boolean enabledByDefault) {
		this.id = id;
		this.category = category;
		this.enabledByDefault = enabledByDefault;
		this.enabled = enabledByDefault;
	}

	public final String id() {
		return id;
	}

	public final Category category() {
		return category;
	}

	public final String nameKey() {
		return "module." + id + ".name";
	}

	public final String descriptionKey() {
		return "module." + id + ".desc";
	}

	public final boolean isEnabled() {
		return enabled;
	}

	public final void setEnabled(boolean enabled) {
		if (this.enabled == enabled) {
			return;
		}
		this.enabled = enabled;
		if (enabled) {
			onEnable();
		} else {
			onDisable();
		}
	}

	public final void toggle() {
		setEnabled(!enabled);
	}

	protected void onEnable() {
	}

	protected void onDisable() {
	}

	/** Restores every setting, including position for HUD widgets, to its default. */
	public void reset() {
		setEnabled(enabledByDefault);
	}

	public void save(JsonObject json) {
		json.addProperty("enabled", enabled);
	}

	public void load(JsonObject json) {
		if (json.has("enabled") && json.get("enabled").isJsonPrimitive()) {
			setEnabled(json.get("enabled").getAsBoolean());
		}
	}
}

package dev.ff777.core.module;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.ff777.core.module.setting.Setting;
import dev.ff777.core.widget.HudContext;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A feature that can be switched on and off and persists its settings.
 * <p>A module is <em>active</em> when the player enabled it and no server policy suspends it.
 * Suspension never changes the saved choice: leaving the server brings the module back.
 * {@link #onEnable()} and {@link #onDisable()} follow the active state.
 */
public abstract class Module {
	private final String id;
	private final Category category;
	private final boolean enabledByDefault;
	private final List<Setting<?>> settings = new ArrayList<Setting<?>>();
	private boolean enabled;
	private boolean suspended;
	private boolean active;

	protected Module(String id, Category category, boolean enabledByDefault) {
		this.id = id;
		this.category = category;
		this.enabledByDefault = enabledByDefault;
		this.enabled = enabledByDefault;
		this.active = enabledByDefault;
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

	/** Registers a setting; call from the constructor. */
	protected final <S extends Setting<?>> S setting(S setting) {
		for (Setting<?> existing : settings) {
			if (existing.id().equals(setting.id())) {
				throw new IllegalArgumentException(id + ": duplicate setting " + setting.id());
			}
		}
		settings.add(setting);
		return setting;
	}

	public final List<Setting<?>> settings() {
		return Collections.unmodifiableList(settings);
	}

	/** The player's own choice, saved in the config. */
	public final boolean isEnabled() {
		return enabled;
	}

	/** Enabled and not suspended: whether the module should actually do anything right now. */
	public final boolean isActive() {
		return active;
	}

	public final boolean isSuspended() {
		return suspended;
	}

	public final void setEnabled(boolean enabled) {
		this.enabled = enabled;
		refresh();
	}

	/** Temporarily turns the module off (server policy) without touching the player's choice. */
	public final void setSuspended(boolean suspended) {
		this.suspended = suspended;
		refresh();
	}

	public final void toggle() {
		setEnabled(!enabled);
	}

	private void refresh() {
		boolean now = enabled && !suspended;
		if (now == active) {
			return;
		}
		active = now;
		if (now) {
			onEnable();
		} else {
			onDisable();
		}
	}

	protected void onEnable() {
	}

	protected void onDisable() {
	}

	/** Called once per game tick (20 per second), whether or not the module is active. */
	public void tick(HudContext ctx) {
	}

	/** Restores every setting, including position for HUD widgets, to its default. */
	public void reset() {
		setEnabled(enabledByDefault);
		for (Setting<?> setting : settings) {
			setting.reset();
		}
	}

	public void save(JsonObject json) {
		json.addProperty("enabled", enabled);
		if (!settings.isEmpty()) {
			JsonObject values = new JsonObject();
			for (Setting<?> setting : settings) {
				values.add(setting.id(), setting.toJson());
			}
			json.add("settings", values);
		}
	}

	public void load(JsonObject json) {
		if (json.has("enabled") && json.get("enabled").isJsonPrimitive()) {
			setEnabled(json.get("enabled").getAsBoolean());
		}
		JsonElement values = json.get("settings");
		if (values != null && values.isJsonObject()) {
			JsonObject obj = values.getAsJsonObject();
			for (Setting<?> setting : settings) {
				JsonElement value = obj.get(setting.id());
				if (value != null) {
					try {
						setting.fromJson(value);
					} catch (RuntimeException ignored) {
						// Keep the current value; one bad entry must not reset the others.
					}
				}
			}
		}
	}
}

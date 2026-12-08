package dev.ff777.core.widget;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Named HUD layouts ("PvP", "building", ...) the player switches between. A layout is which widgets are on and
 * where they sit, how big they are and how they align; widget settings are shared by all profiles.
 * <p>The live layout is always the widgets themselves; the stored copy of the active profile is refreshed on
 * every switch and save, so nothing is lost when the game closes.
 */
public final class HudProfiles {
	public static final List<String> SLOTS = Collections.unmodifiableList(Arrays.asList("default", "pvp", "build", "record", "extra"));

	private final Map<String, JsonObject> stored = new LinkedHashMap<String, JsonObject>();
	private String active = SLOTS.get(0);

	public String active() {
		return active;
	}

	/** True when {@code slot} has a layout of its own (an empty slot starts as a copy of the current one). */
	public boolean hasLayout(String slot) {
		return stored.containsKey(slot);
	}

	/** Stores the current layout into the active profile, then shows {@code slot}. */
	public void switchTo(String slot, List<HudWidget> widgets) {
		if (!SLOTS.contains(slot)) {
			return;
		}
		stored.put(active, capture(widgets));
		active = slot;
		JsonObject layout = stored.get(slot);
		if (layout != null) {
			apply(layout, widgets);
		}
	}

	public static JsonObject capture(List<HudWidget> widgets) {
		JsonObject out = new JsonObject();
		for (HudWidget widget : widgets) {
			out.add(widget.id(), widget.saveLayout());
		}
		return out;
	}

	/** Applies a captured layout. Widgets the layout does not mention (added in a later version) are left alone. */
	public static void apply(JsonObject layout, List<HudWidget> widgets) {
		for (HudWidget widget : widgets) {
			JsonElement e = layout.get(widget.id());
			if (e != null && e.isJsonObject()) {
				widget.loadLayout(e.getAsJsonObject());
			}
		}
	}

	public JsonObject save(List<HudWidget> widgets) {
		stored.put(active, capture(widgets));
		JsonObject json = new JsonObject();
		json.addProperty("active", active);
		JsonObject layouts = new JsonObject();
		for (Map.Entry<String, JsonObject> e : stored.entrySet()) {
			layouts.add(e.getKey(), e.getValue());
		}
		json.add("layouts", layouts);
		return json;
	}

	/** Reads the stored profiles. The widgets already hold the active layout (from their own config entries). */
	public void load(JsonElement json) {
		stored.clear();
		active = SLOTS.get(0);
		if (json == null || !json.isJsonObject()) {
			return;
		}
		JsonObject obj = json.getAsJsonObject();
		JsonElement layouts = obj.get("layouts");
		if (layouts != null && layouts.isJsonObject()) {
			for (Map.Entry<String, JsonElement> e : layouts.getAsJsonObject().entrySet()) {
				if (SLOTS.contains(e.getKey()) && e.getValue().isJsonObject()) {
					stored.put(e.getKey(), e.getValue().getAsJsonObject());
				}
			}
		}
		JsonElement a = obj.get("active");
		if (a != null && a.isJsonPrimitive() && SLOTS.contains(a.getAsString())) {
			active = a.getAsString();
		}
	}
}

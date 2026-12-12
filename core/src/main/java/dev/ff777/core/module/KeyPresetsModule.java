package dev.ff777.core.module;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.ff777.core.FF777Core;
import dev.ff777.core.game.KeyBindingInfo;
import dev.ff777.core.ui.KeyPresetsScreen;
import dev.ff777.core.ui.UiScreen;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Saved sets of the game's key bindings ("PvP", "building"...) to switch between, and a list of keys bound to
 * more than one action. Presets only hold what the controls screen holds.
 */
public final class KeyPresetsModule extends Module implements HasScreen {
	public static final int SLOTS = 4;
	private static final int MAX_BINDINGS = 1000;

	private final Map<Integer, Map<String, String>> presets = new LinkedHashMap<Integer, Map<String, String>>();

	public KeyPresetsModule() {
		super("keypresets", Category.UTILITY, true);
	}

	/** Stores the given bindings in {@code slot} (0-based). */
	public void store(int slot, List<KeyBindingInfo> bindings) {
		if (slot < 0 || slot >= SLOTS) {
			return;
		}
		Map<String, String> keys = new LinkedHashMap<String, String>();
		for (KeyBindingInfo b : bindings) {
			if (keys.size() < MAX_BINDINGS) {
				keys.put(b.id, b.key);
			}
		}
		presets.put(slot, keys);
	}

	/** The stored bindings of {@code slot}, or null when it is empty. */
	public Map<String, String> preset(int slot) {
		return presets.get(slot);
	}

	public void clear(int slot) {
		presets.remove(slot);
	}

	/** How many bindings in {@code preset} differ from the current ones. */
	public static int differences(Map<String, String> preset, List<KeyBindingInfo> current) {
		int n = 0;
		for (KeyBindingInfo b : current) {
			String key = preset.get(b.id);
			if (key != null && !key.equals(b.key)) {
				n++;
			}
		}
		return n;
	}

	/** Keys bound to more than one action: each entry is {key label, "action, action..."}. */
	public static List<String[]> conflicts(List<KeyBindingInfo> bindings) {
		Map<String, List<KeyBindingInfo>> byKey = new LinkedHashMap<String, List<KeyBindingInfo>>();
		for (KeyBindingInfo b : bindings) {
			if (b.key.isEmpty()) {
				continue;
			}
			List<KeyBindingInfo> list = byKey.get(b.key);
			if (list == null) {
				list = new ArrayList<KeyBindingInfo>();
				byKey.put(b.key, list);
			}
			list.add(b);
		}
		List<String[]> out = new ArrayList<String[]>();
		for (List<KeyBindingInfo> list : byKey.values()) {
			if (list.size() < 2) {
				continue;
			}
			StringBuilder names = new StringBuilder();
			for (KeyBindingInfo b : list) {
				if (names.length() > 0) {
					names.append(", ");
				}
				names.append(b.name);
			}
			out.add(new String[] {list.get(0).keyLabel, names.toString()});
		}
		return out;
	}

	@Override
	public String screenButtonKey() {
		return "keypresets.manage";
	}

	@Override
	public UiScreen createScreen(FF777Core core, UiScreen parent) {
		return new KeyPresetsScreen(core, this, parent);
	}

	@Override
	public void save(JsonObject json) {
		super.save(json);
		JsonObject out = new JsonObject();
		for (Map.Entry<Integer, Map<String, String>> e : presets.entrySet()) {
			JsonObject keys = new JsonObject();
			for (Map.Entry<String, String> k : e.getValue().entrySet()) {
				keys.addProperty(k.getKey(), k.getValue());
			}
			out.add(String.valueOf(e.getKey()), keys);
		}
		json.add("presets", out);
	}

	@Override
	public void load(JsonObject json) {
		super.load(json);
		presets.clear();
		JsonElement stored = json.get("presets");
		if (stored == null || !stored.isJsonObject()) {
			return;
		}
		for (Map.Entry<String, JsonElement> e : stored.getAsJsonObject().entrySet()) {
			try {
				int slot = Integer.parseInt(e.getKey());
				if (slot < 0 || slot >= SLOTS || !e.getValue().isJsonObject()) {
					continue;
				}
				Map<String, String> keys = new LinkedHashMap<String, String>();
				for (Map.Entry<String, JsonElement> k : e.getValue().getAsJsonObject().entrySet()) {
					if (keys.size() < MAX_BINDINGS && k.getValue().isJsonPrimitive()) {
						keys.put(k.getKey(), k.getValue().getAsString());
					}
				}
				presets.put(slot, keys);
			} catch (RuntimeException ignored) {
				// Skip a damaged slot.
			}
		}
	}
}

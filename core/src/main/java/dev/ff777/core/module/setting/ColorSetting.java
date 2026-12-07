package dev.ff777.core.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.ff777.core.render.Theme;

/**
 * An ARGB color. The UI offers a palette (no text input in game screens yet); the config file accepts
 * any "#AARRGGBB" or "#RRGGBB" value, so players can still use exact colors.
 */
public final class ColorSetting extends Setting<Integer> {
	/** Colors offered in the settings screen: FF777 tokens first, then common high-visibility colors. */
	public static final int[] PALETTE = {
		Theme.WHITE, Theme.GOLD_500, Theme.GOLD_300, Theme.BLUE_300, Theme.BLUE_500,
		0xFF22D3EE, 0xFF4ADE80, 0xFFFACC15, 0xFFF97316, 0xFFEF4444, 0xFFEC4899, 0xFFA855F7, 0xFF000000
	};

	public ColorSetting(String id, int defaultArgb) {
		super(id, defaultArgb);
	}

	public int argb() {
		return get();
	}

	public static String toHex(int argb) {
		String hex = Integer.toHexString(argb).toUpperCase();
		while (hex.length() < 8) {
			hex = "0" + hex;
		}
		return "#" + hex;
	}

	/** Parses "#AARRGGBB" or "#RRGGBB" (opaque). Returns null when the text is not a color. */
	public static Integer parse(String text) {
		if (text == null) {
			return null;
		}
		String s = text.trim();
		if (s.startsWith("#")) {
			s = s.substring(1);
		}
		if (s.length() != 6 && s.length() != 8) {
			return null;
		}
		try {
			long v = Long.parseLong(s, 16);
			return (int) (s.length() == 6 ? 0xFF000000L | v : v);
		} catch (NumberFormatException e) {
			return null;
		}
	}

	@Override
	public JsonElement toJson() {
		return new JsonPrimitive(toHex(get()));
	}

	@Override
	public void fromJson(JsonElement json) {
		if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
			Integer parsed = parse(json.getAsString());
			if (parsed != null) {
				set(parsed);
			}
		}
	}
}

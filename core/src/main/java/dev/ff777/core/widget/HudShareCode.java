package dev.ff777.core.widget;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.util.Base64;
import java.util.List;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * A HUD layout as a short text to paste to a friend: which widgets are on, where they sit, their size and
 * alignment. Nothing else is in a code (no settings, no names, no server data), and reading one only ever
 * moves widgets around.
 */
public final class HudShareCode {
	public static final String PREFIX = "FF777HUD1-";
	private static final Charset UTF8 = Charset.forName("UTF-8");
	private static final int MAX_CODE = 40000;
	private static final int MAX_JSON = 200000;

	private HudShareCode() {
	}

	public static String encode(List<HudWidget> widgets) {
		byte[] json = HudProfiles.capture(widgets).toString().getBytes(UTF8);
		Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
		deflater.setInput(json);
		deflater.finish();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] buffer = new byte[4096];
		while (!deflater.finished()) {
			out.write(buffer, 0, deflater.deflate(buffer));
		}
		deflater.end();
		return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
	}

	/**
	 * Reads a code into a layout.
	 * @throws IllegalArgumentException when the text is not a FF777 HUD code
	 */
	public static JsonObject decode(String code) {
		if (code == null) {
			throw new IllegalArgumentException("empty");
		}
		String text = code.replaceAll("\\s+", "");
		if (!text.startsWith(PREFIX) || text.length() > MAX_CODE) {
			throw new IllegalArgumentException("not a HUD code");
		}
		byte[] packed;
		try {
			packed = Base64.getUrlDecoder().decode(text.substring(PREFIX.length()));
		} catch (IllegalArgumentException e) {
			throw new IllegalArgumentException("damaged code");
		}
		Inflater inflater = new Inflater();
		inflater.setInput(packed);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] buffer = new byte[4096];
		try {
			while (!inflater.finished()) {
				int n = inflater.inflate(buffer);
				if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) {
					throw new IllegalArgumentException("damaged code");
				}
				out.write(buffer, 0, n);
				if (out.size() > MAX_JSON) {
					throw new IllegalArgumentException("code too large");
				}
			}
		} catch (DataFormatException e) {
			throw new IllegalArgumentException("damaged code");
		} finally {
			inflater.end();
		}
		try {
			JsonElement parsed = new JsonParser().parse(new String(out.toByteArray(), UTF8));
			if (!parsed.isJsonObject()) {
				throw new IllegalArgumentException("damaged code");
			}
			return parsed.getAsJsonObject();
		} catch (RuntimeException e) {
			throw new IllegalArgumentException("damaged code");
		}
	}

	/** Applies a code to the widgets. Returns how many widgets the code placed. */
	public static int apply(String code, List<HudWidget> widgets) {
		JsonObject layout = decode(code);
		int known = 0;
		for (HudWidget widget : widgets) {
			if (layout.has(widget.id()) && layout.get(widget.id()).isJsonObject()) {
				known++;
			}
		}
		if (known == 0) {
			throw new IllegalArgumentException("no widgets in code");
		}
		HudProfiles.apply(layout, widgets);
		return known;
	}
}

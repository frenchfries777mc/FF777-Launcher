package dev.ff777.core;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.Charset;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/** Tiny UTF-8 translation table shared by every version (Korean and English for now). */
public final class Lang {
	private static final String FALLBACK = "en_us";
	private final Map<String, Properties> tables = new HashMap<String, Properties>();
	private String code = FALLBACK;

	public Lang() {
		tables.put("en_us", load("en_us"));
		tables.put("ko_kr", load("ko_kr"));
	}

	public void setLanguage(String minecraftCode) {
		String normalized = minecraftCode == null ? FALLBACK : minecraftCode.toLowerCase();
		code = tables.containsKey(normalized) ? normalized : FALLBACK;
	}

	public String t(String key) {
		String value = tables.get(code).getProperty(key);
		if (value == null) {
			value = tables.get(FALLBACK).getProperty(key);
		}
		return value != null ? value : key;
	}

	/** True when {@code key} has a translation in the current language or in English. */
	public boolean has(String key) {
		return tables.get(code).getProperty(key) != null || tables.get(FALLBACK).getProperty(key) != null;
	}

	/** Translates {@code key}, or {@code fallbackKey} when {@code key} has no translation. */
	public String tOr(String key, String fallbackKey) {
		return has(key) ? t(key) : t(fallbackKey);
	}

	public String t(String key, Object... args) {
		return String.format(t(key), args);
	}

	private static Properties load(String code) {
		Properties props = new Properties();
		InputStream in = Lang.class.getResourceAsStream("/ff777core/lang/" + code + ".properties");
		if (in == null) {
			return props;
		}
		try {
			Reader reader = new InputStreamReader(in, Charset.forName("UTF-8"));
			try {
				props.load(reader);
			} finally {
				reader.close();
			}
		} catch (Exception e) {
			// Missing translations fall back to English or the key itself.
		}
		return props;
	}
}

package dev.ff777.core.widget;

import java.util.Locale;

/** Number formatting shared by widgets (always with a dot, whatever the system locale). */
public final class Fmt {
	private Fmt() {
	}

	public static String decimal(double value, int digits) {
		return String.format(Locale.ROOT, "%." + digits + "f", value);
	}

	/** h:mm:ss, or m:ss under an hour. */
	public static String duration(long nanos) {
		long seconds = Math.max(0, nanos / 1_000_000_000L);
		long h = seconds / 3600;
		long m = seconds / 60 % 60;
		long s = seconds % 60;
		if (h > 0) {
			return h + ":" + two(m) + ":" + two(s);
		}
		return m + ":" + two(s);
	}

	/** "523 m" or "1.24 km". */
	public static String distance(double blocks) {
		if (blocks < 1000) {
			return Math.round(blocks) + " m";
		}
		return decimal(blocks / 1000, 2) + " km";
	}

	private static String two(long v) {
		return v < 10 ? "0" + v : String.valueOf(v);
	}
}

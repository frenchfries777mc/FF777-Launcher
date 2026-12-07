package dev.ff777.core.game;

/** One active status effect on the player. {@code handle} is the version's own effect object (for its icon). */
public final class EffectInfo {
	public final Object handle;
	/** Effect name in the player's language. */
	public final String name;
	/** 0 for level I. */
	public final int amplifier;
	public final int durationTicks;
	public final boolean infinite;
	public final boolean beneficial;

	public EffectInfo(Object handle, String name, int amplifier, int durationTicks, boolean infinite, boolean beneficial) {
		this.handle = handle;
		this.name = name == null ? "" : name;
		this.amplifier = amplifier;
		this.durationTicks = durationTicks;
		this.infinite = infinite;
		this.beneficial = beneficial;
	}

	/** "Speed II": level shown in Roman numerals like the game does, nothing for level I. */
	public String displayName() {
		return amplifier <= 0 ? name : name + " " + roman(amplifier + 1);
	}

	/** Remaining time as m:ss, or the infinity sign. */
	public String time() {
		if (infinite) {
			return "∞";
		}
		int seconds = Math.max(0, durationTicks / 20);
		int minutes = seconds / 60;
		return minutes + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
	}

	public static String roman(int n) {
		if (n <= 0 || n > 3999) {
			return String.valueOf(n);
		}
		int[] values = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
		String[] symbols = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
		StringBuilder out = new StringBuilder();
		for (int i = 0; i < values.length; i++) {
			while (n >= values[i]) {
				out.append(symbols[i]);
				n -= values[i];
			}
		}
		return out.toString();
	}
}

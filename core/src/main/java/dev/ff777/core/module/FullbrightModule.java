package dev.ff777.core.module;

import dev.ff777.core.module.setting.IntSetting;

/**
 * Fullbright: raises the game's brightness (gamma) past the slider's limit, the same thing as editing
 * {@code gamma} in options.txt. The player's own brightness option is never changed.
 */
public final class FullbrightModule extends Module {
	public static final String ID = "fullbright";
	/** Gamma at 100%: enough for every block to be drawn at full light. */
	private static final float MAX_GAMMA = 15f;

	private final IntSetting level = setting(new IntSetting("level", 100, 10, 100).format(new IntSetting.Format() {
		@Override
		public String format(int value) {
			return value + "%";
		}
	}));

	public FullbrightModule() {
		super(ID, Category.UTILITY, false);
	}

	/** The gamma the lightmap should use, given the player's own setting (0 to 1 in vanilla). */
	public float gamma(float original) {
		if (!isActive()) {
			return original;
		}
		return Math.max(original, 1f + (MAX_GAMMA - 1f) * level.value() / 100f);
	}
}

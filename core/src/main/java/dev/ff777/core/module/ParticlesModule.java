package dev.ff777.core.module;

import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.module.setting.IntSetting;

/**
 * Particle options: more (or the usual amount of) critical-hit and enchanted-hit particles, and no block
 * breaking particles. Only how many particles are drawn changes; whether a hit was critical is still decided
 * by the game.
 */
public final class ParticlesModule extends Module {
	public static final String ID = "particles";

	private static final IntSetting.Format TIMES = new IntSetting.Format() {
		@Override
		public String format(int value) {
			return "x" + value;
		}
	};
	private final IntSetting crit = setting(new IntSetting("crit", 2, 1, 5).format(TIMES));
	private final IntSetting enchant = setting(new IntSetting("enchant", 2, 1, 5).format(TIMES));
	private final BoolSetting hideBlockBreak = setting(new BoolSetting("hideBlockBreak", false));

	public ParticlesModule() {
		super(ID, Category.PVP, false);
	}

	/** How many times to spawn the critical-hit particles of one hit (1 = vanilla). */
	public int critTimes() {
		return isActive() ? crit.value() : 1;
	}

	public int enchantTimes() {
		return isActive() ? enchant.value() : 1;
	}

	public boolean hideBlockBreak() {
		return isActive() && hideBlockBreak.on();
	}
}

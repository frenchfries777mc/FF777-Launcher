package dev.ff777.core.module;

import dev.ff777.core.module.setting.ColorSetting;
import dev.ff777.core.module.setting.IntSetting;
import dev.ff777.core.render.Theme;

/** Color, opacity and thickness of the outline around the block being looked at. */
public final class BlockOutlineModule extends Module {
	private final ColorSetting color = setting(new ColorSetting("color", Theme.GOLD_500));
	private final IntSetting opacity = setting(new IntSetting("opacity", 80, 10, 100).format(new IntSetting.Format() {
		@Override
		public String format(int value) {
			return value + "%";
		}
	}));
	private final IntSetting thickness = setting(new IntSetting("thickness", 2, 1, 6).format(new IntSetting.Format() {
		@Override
		public String format(int value) {
			return "x" + widthMultiplier(value);
		}
	}));

	public BlockOutlineModule() {
		super("outline", Category.UTILITY, false);
	}

	/** ARGB line color with the chosen opacity applied. */
	public int argb() {
		int baseAlpha = (color.argb() >>> 24) & 0xFF;
		return Theme.withAlpha(color.argb(), Math.round(baseAlpha * opacity.value() / 100f));
	}

	/** Multiplier for the game's own line width: 1 = vanilla, up to 3.5. */
	public float widthMultiplier() {
		return widthMultiplier(thickness.value());
	}

	static float widthMultiplier(int step) {
		return 1f + (step - 1) * 0.5f;
	}
}

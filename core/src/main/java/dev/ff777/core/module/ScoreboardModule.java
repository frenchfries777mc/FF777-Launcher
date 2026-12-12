package dev.ff777.core.module;

import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.module.setting.IntSetting;

/** The sidebar scoreboard on the right: hide it, hide the red numbers, or change its size. */
public final class ScoreboardModule extends Module {
	public static final String ID = "scoreboard";

	private final BoolSetting hide = setting(new BoolSetting("hide", false));
	private final BoolSetting hideNumbers = setting(new BoolSetting("hideNumbers", true));
	private final IntSetting scale = setting(new IntSetting("scale", 100, 50, 150).format(new IntSetting.Format() {
		@Override
		public String format(int value) {
			return value + "%";
		}
	}));

	public ScoreboardModule() {
		super(ID, Category.HUD, false);
	}

	public boolean hidden() {
		return isActive() && hide.on();
	}

	public boolean hideNumbers() {
		return isActive() && hideNumbers.on();
	}

	public float scale() {
		return isActive() ? scale.value() / 100f : 1f;
	}

	/** True for the text of a vanilla score on old versions: the red color code followed by a number. */
	public static boolean isScoreText(String text) {
		if (text == null || text.length() < 3 || text.charAt(0) != '\u00a7' || text.charAt(1) != 'c') {
			return false;
		}
		int i = text.charAt(2) == '-' ? 3 : 2;
		if (i >= text.length()) {
			return false;
		}
		for (; i < text.length(); i++) {
			if (text.charAt(i) < '0' || text.charAt(i) > '9') {
				return false;
			}
		}
		return true;
	}
}

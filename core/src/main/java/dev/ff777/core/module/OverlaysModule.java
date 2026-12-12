package dev.ff777.core.module;

import dev.ff777.core.FF777Core;
import dev.ff777.core.module.setting.IntSetting;
import dev.ff777.core.module.setting.Setting;

/**
 * Lowers what covers the view in first person: the fire overlay while burning and a held shield.
 * Purely visual; nothing else about fire or shields changes.
 */
public final class OverlaysModule extends Module {
	public static final String ID = "overlays";

	private static final IntSetting.Format PERCENT = new IntSetting.Format() {
		@Override
		public String format(int value) {
			return value == 0 ? "-" : value + "%";
		}
	};
	private final IntSetting fire = setting(new IntSetting("fire", 60, 0, 100).format(PERCENT));
	private final IntSetting shield = setting(new IntSetting("shield", 40, 0, 100).format(PERCENT).<IntSetting>visibleWhen(new Setting.Visibility() {
		@Override
		public boolean visible() {
			// Shields came with the 1.9 combat update, like the attack cooldown.
			FF777Core core = FF777Core.get();
			return core == null || core.game().hasAttackCooldown();
		}
	}));

	public OverlaysModule() {
		super(ID, Category.PVP, false);
	}

	/** How far down to move the fire overlay, in the overlay's own units (0 = vanilla, 0.5 = nearly off screen). */
	public float fireOffset() {
		return isActive() ? fire.value() / 100f * 0.5f : 0f;
	}

	/** How far down to move a held shield, in hand-space units (0 = vanilla). */
	public float shieldOffset() {
		return isActive() ? shield.value() / 100f * 0.45f : 0f;
	}
}

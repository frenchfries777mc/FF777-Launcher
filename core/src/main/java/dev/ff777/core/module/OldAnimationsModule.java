package dev.ff777.core.module;

import dev.ff777.core.FF777Core;
import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.module.setting.Setting;

/**
 * Old-style first person animations. Visual only: when and how hard hits land is unchanged.
 * <ul>
 * <li>Before 1.9 (1.8.9): the swing is shown while blocking with a sword or using an item, as in 1.7.</li>
 * <li>1.9 and newer: the held item does not dip and rise again after every swing (the attack cooldown is
 * still there and still shown by the crosshair or the cooldown bar).</li>
 * </ul>
 */
public final class OldAnimationsModule extends Module {
	public static final String ID = "oldanimations";

	private final BoolSetting blockHit = setting(new BoolSetting("blockHit", true).<BoolSetting>visibleWhen(new Setting.Visibility() {
		@Override
		public boolean visible() {
			return !hasCooldown();
		}
	}));
	private final BoolSetting noCooldownDip = setting(new BoolSetting("noCooldownDip", true).<BoolSetting>visibleWhen(new Setting.Visibility() {
		@Override
		public boolean visible() {
			return hasCooldown();
		}
	}));

	public OldAnimationsModule() {
		super(ID, Category.PVP, false);
	}

	private static boolean hasCooldown() {
		FF777Core core = FF777Core.get();
		return core == null || core.game().hasAttackCooldown();
	}

	/** 1.8.9: show the swing while blocking or using an item. */
	public boolean blockHit() {
		return isActive() && blockHit.on();
	}

	/** 1.9+: keep the held item up during the attack cooldown. */
	public boolean noCooldownDip() {
		return isActive() && noCooldownDip.on();
	}
}

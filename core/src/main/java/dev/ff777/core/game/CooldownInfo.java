package dev.ff777.core.game;

/** An item on cooldown (ender pearl, shield, chorus fruit...), as the game shows it greyed out in the hotbar. */
public final class CooldownInfo {
	/** The version's own item stack, for its icon. */
	public final Object handle;
	/** Stable id of the cooldown (item id or cooldown group). */
	public final String key;
	public final String name;
	/** Part of the cooldown still to go, 1 right after use down to 0. */
	public final float remaining;

	public CooldownInfo(Object handle, String key, String name, float remaining) {
		this.handle = handle;
		this.key = key == null ? "" : key;
		this.name = name == null ? "" : name;
		this.remaining = Math.max(0f, Math.min(1f, remaining));
	}
}

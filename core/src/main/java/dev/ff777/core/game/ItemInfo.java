package dev.ff777.core.game;

/** Version-independent snapshot of an item stack. {@code handle} is the version's own stack object. */
public final class ItemInfo {
	public final Object handle;
	public final boolean damageable;
	public final int damage;
	public final int maxDamage;
	public final int count;
	public final ItemKind kind;
	/** Display name in the player's language (may be empty when the adapter does not provide it). */
	public final String name;

	public ItemInfo(Object handle, boolean damageable, int damage, int maxDamage, int count) {
		this(handle, damageable, damage, maxDamage, count, ItemKind.OTHER, "");
	}

	public ItemInfo(Object handle, boolean damageable, int damage, int maxDamage, int count, ItemKind kind, String name) {
		this.handle = handle;
		this.damageable = damageable;
		this.damage = damage;
		this.maxDamage = maxDamage;
		this.count = count;
		this.kind = kind == null ? ItemKind.OTHER : kind;
		this.name = name == null ? "" : name;
	}

	public int remaining() {
		return maxDamage - damage;
	}

	/** Remaining durability in [0, 1]; 1 for items without durability. */
	public float durabilityFraction() {
		if (!damageable || maxDamage <= 0) {
			return 1f;
		}
		return Math.max(0f, Math.min(1f, remaining() / (float) maxDamage));
	}
}

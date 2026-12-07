package dev.ff777.core.game;

/** The few item categories FF777 needs to tell apart, decided by the version adapter. */
public enum ItemKind {
	/** Places a block (what bridging uses). */
	BLOCK,
	ARROW,
	/** Saves the holder from death (totem of undying, or any item with that ability). */
	TOTEM,
	/** Bow or crossbow. */
	RANGED_WEAPON,
	OTHER
}

package dev.ff777.core.game;

/** What the player is doing while holding the use button, decided by the version adapter. */
public enum UseKind {
	NONE,
	BOW,
	CROSSBOW,
	TRIDENT,
	/** Blocking: a raised shield, or a sword on versions where swords block. */
	SHIELD,
	/** Eating, drinking and anything else. */
	OTHER
}

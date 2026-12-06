package dev.ff777.core.game;

/** Read-only view of the running game, implemented by each Minecraft version adapter. */
public interface GameView {
	int fps();

	/** True when a player and level exist (i.e. not on the title screen). */
	boolean inWorld();

	double x();

	double y();

	double z();

	/** Horizontal facing as a lowercase direction name: north, south, east or west. */
	String facing();

	/** Round-trip latency in milliseconds, or -1 if unknown. */
	int pingMs();

	boolean keyDown(GameKey key);

	/** Short display label of the key currently bound to {@code key} (e.g. "W"). */
	String keyLabel(GameKey key);

	/** The item in {@code slot}, or null when empty or not available on this version. */
	ItemInfo equipment(EquipSlot slot);

	/** Minecraft language code, e.g. "en_us" or "ko_kr". */
	String languageCode();
}

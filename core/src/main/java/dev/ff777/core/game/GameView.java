package dev.ff777.core.game;

import java.util.Collections;
import java.util.List;

/**
 * View of the running game, implemented by each Minecraft version adapter.
 * <p>Everything here is information the player can already see in vanilla (F3 screen, inventory,
 * status effects). FF777 only presents it differently; it never reaches into other entities' hidden
 * state or changes how the game plays. Default methods let an older adapter skip what it cannot provide
 * yet: the features that need it then simply show nothing.
 */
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

	// ---- Player state (M6) ----

	default boolean dead() {
		return false;
	}

	/** Ticks left of the player's own hurt animation (10 right after taking damage, then counting down). */
	default int hurtTime() {
		return 0;
	}

	/** Creative/spectator flight or elytra gliding: movement that does not count for speed records. */
	default boolean flying() {
		return false;
	}

	default boolean riding() {
		return false;
	}

	default boolean spectator() {
		return false;
	}

	/** Attack strength in [0, 1] (1 = fully charged); always 1 on versions without a cooldown. */
	default float attackCooldown() {
		return 1f;
	}

	/** False on versions with no attack cooldown at all (before 1.9): cooldown displays are then hidden. */
	default boolean hasAttackCooldown() {
		return true;
	}

	/** True in first person, where the crosshair is shown. */
	default boolean firstPerson() {
		return true;
	}

	/**
	 * Hurt animation ticks of an entity the player attacked ({@code entity} is the handle passed to
	 * {@code FF777Core#onAttack}), or -1 when it is gone. Every client sees this animation.
	 */
	default int entityHurtTime(Object entity) {
		return -1;
	}

	/** Total number of items of {@code kind} in the player's inventory (all slots, including the off hand). */
	default int countItems(ItemKind kind) {
		return 0;
	}

	/** Total number of items equal to the one in the main hand, across the inventory. */
	default int countLikeHeld() {
		return 0;
	}

	/** Active status effects, in the order the game lists them. */
	default List<EffectInfo> effects() {
		return Collections.emptyList();
	}

	/**
	 * Address of the multiplayer server being played on as typed by the player (host[:port]), or null in
	 * singleplayer / on the title screen.
	 */
	default String serverAddress() {
		return null;
	}

	// ---- More player state (widgets added in 2026-12) ----

	/** Where the player looks horizontally, Minecraft degrees: 0 = south, 90 = west, 180 = north, 270 = east. */
	default float yaw() {
		return 0f;
	}

	default float health() {
		return 20f;
	}

	default float maxHealth() {
		return 20f;
	}

	/** Extra golden hearts (absorption). */
	default float absorption() {
		return 0f;
	}

	/** Items on cooldown that the player carries (hotbar, off hand, inventory), each item once. */
	default List<CooldownInfo> itemCooldowns() {
		return Collections.emptyList();
	}

	/** False on versions without item cooldowns at all (before 1.9). */
	default boolean hasItemCooldowns() {
		return true;
	}

	/** Players in the tab list, or -1 when unknown. */
	default int playerCount() {
		return -1;
	}

	/** Dimension id such as "minecraft:overworld", or null. */
	default String dimension() {
		return null;
	}

	/** Block light (torches, lava...) at the player's feet, 0 to 15, or -1 when unknown. */
	default int blockLight() {
		return -1;
	}

	/** Sky light at the player's feet, 0 to 15, or -1 when unknown. */
	default int skyLight() {
		return -1;
	}

	/** Name of the biome the player stands in, in the player's language, or null. */
	default String biome() {
		return null;
	}

	/** The player's own account name (known on the title screen too), or null. */
	default String playerName() {
		return null;
	}

	/** Puts text on the system clipboard (the game's own clipboard support). */
	default void setClipboard(String text) {
	}

	// ---- Display toggles ----

	/** Whether vanilla entity hitboxes (F3+B) are shown. */
	default boolean hitboxesShown() {
		return false;
	}

	/** Shows or hides vanilla entity hitboxes, exactly like pressing F3+B. */
	default void setHitboxesShown(boolean shown) {
	}
}

package dev.ff777.core.game;

/** One of the game's key bindings as the controls screen lists it. */
public final class KeyBindingInfo {
	/** Stable id of the binding, e.g. "key.forward". */
	public final String id;
	/** Name in the player's language. */
	public final String name;
	/** The bound key in the form the adapter can apply again; empty when nothing is bound. */
	public final String key;
	/** Short label of the bound key for display. */
	public final String keyLabel;

	public KeyBindingInfo(String id, String name, String key, String keyLabel) {
		this.id = id;
		this.name = name == null ? id : name;
		this.key = key == null ? "" : key;
		this.keyLabel = keyLabel == null ? "" : keyLabel;
	}
}

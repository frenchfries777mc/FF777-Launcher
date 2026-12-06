package dev.ff777.core.module;

public enum Category {
	HUD("category.hud"),
	PVP("category.pvp"),
	UTILITY("category.utility");

	public final String langKey;

	Category(String langKey) {
		this.langKey = langKey;
	}
}

package dev.ff777.core.module;

import dev.ff777.core.FF777Core;
import dev.ff777.core.module.setting.BoolSetting;

/**
 * Streamer mode, for recording and streaming: replaces the player's own name wherever the game draws text
 * (chat, tab list, name tag, scoreboard) and hides coordinates and the server address in FF777's widgets.
 * Only what is drawn on this screen changes; nothing is sent differently to the server. The F3 screen is
 * not covered.
 */
public final class StreamerModule extends Module {
	public static final String ID = "streamer";
	public static final String HIDDEN = "???";

	private final BoolSetting hideName = setting(new BoolSetting("hideName", true));
	private final BoolSetting hideCoords = setting(new BoolSetting("hideCoords", true));
	private final BoolSetting hideServer = setting(new BoolSetting("hideServer", true));
	private String alias = "You";

	public StreamerModule() {
		super(ID, Category.UTILITY, false);
	}

	public void setAlias(String alias) {
		this.alias = alias == null || alias.isEmpty() ? "You" : alias;
	}

	/** Text as it should be drawn: the player's own name replaced, everything else untouched. */
	public String filter(String text, String ownName) {
		if (text == null || ownName == null || ownName.length() < 3 || !isActive() || !hideName.on() || text.indexOf(ownName) < 0) {
			return text;
		}
		return text.replace(ownName, alias);
	}

	public boolean hidesCoords() {
		return isActive() && hideCoords.on();
	}

	public boolean hidesServer() {
		return isActive() && hideServer.on();
	}

	/** For widgets: true when coordinates must not be shown right now. */
	public static boolean coordsHidden() {
		FF777Core core = FF777Core.get();
		return core != null && core.streamer().hidesCoords();
	}

	public static boolean serverHidden() {
		FF777Core core = FF777Core.get();
		return core != null && core.streamer().hidesServer();
	}
}

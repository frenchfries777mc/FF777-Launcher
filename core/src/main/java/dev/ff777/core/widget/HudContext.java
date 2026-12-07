package dev.ff777.core.widget;

import dev.ff777.core.Lang;
import dev.ff777.core.game.GameView;
import dev.ff777.core.input.ClickTracker;
import dev.ff777.core.session.GameSession;

/** Everything a widget needs for one frame (or a module for one tick). */
public final class HudContext {
	public final GameView game;
	public final ClickTracker clicks;
	public final Lang lang;
	public final long nowNanos;
	/** True inside the HUD editor: widgets should stay visible even without live data. */
	public final boolean editing;
	public final GameSession session;

	public HudContext(GameView game, ClickTracker clicks, Lang lang, long nowNanos, boolean editing) {
		this(game, clicks, lang, nowNanos, editing, new GameSession());
	}

	public HudContext(GameView game, ClickTracker clicks, Lang lang, long nowNanos, boolean editing, GameSession session) {
		this.game = game;
		this.clicks = clicks;
		this.lang = lang;
		this.nowNanos = nowNanos;
		this.editing = editing;
		this.session = session;
	}

	/** True when there is no world, so sample values are shown instead of live ones. */
	public boolean sample() {
		return !game.inWorld();
	}

	/** Widgets that only matter in certain moments (combo, warnings) show a preview while editing. */
	public boolean preview() {
		return editing || sample();
	}
}

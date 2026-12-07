package dev.ff777.core.module;

import dev.ff777.core.widget.HudContext;

/**
 * Vanilla entity hitboxes (F3+B), switched from the menu. Only the moments when this module turns on or
 * off change the game's setting, so pressing F3+B by hand still works as usual.
 */
public final class HitboxesModule extends Module {
	private Boolean applied;

	public HitboxesModule() {
		super("hitboxes", Category.PVP, false);
	}

	@Override
	public void tick(HudContext ctx) {
		if (!ctx.game.inWorld()) {
			return;
		}
		boolean want = isActive();
		if (applied == null) {
			// First tick in a world: only turn hitboxes on; never hide what the player enabled with F3+B.
			if (want && !ctx.game.hitboxesShown()) {
				ctx.game.setHitboxesShown(true);
			}
		} else if (want != applied && ctx.game.hitboxesShown() != want) {
			ctx.game.setHitboxesShown(want);
		}
		applied = want;
	}
}

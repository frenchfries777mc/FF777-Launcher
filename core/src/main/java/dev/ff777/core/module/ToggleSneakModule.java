package dev.ff777.core.module;

import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.widget.HudContext;
import dev.ff777.core.widget.RowsWidget;
import java.util.List;

/**
 * Toggle sneak: pressing the sneak key once keeps sneaking on, pressing it again turns it off.
 * <p>It only ever follows the player's own key presses: it never starts sneaking by itself (no auto-sneak at
 * edges or anywhere else). It turns off when leaving the world or dying. Off by default, and server rules can
 * turn it off. While toggled it shows a small status line that can be moved in the HUD editor.
 */
public final class ToggleSneakModule extends RowsWidget {
	public static final String ID = "togglesneak";

	private final BoolSetting showStatus = setting(new BoolSetting("showStatus", true));
	private boolean toggled;

	public ToggleSneakModule() {
		super(ID, Category.UTILITY, false, Anchor.TOP_LEFT);
	}

	/** Called for every press of the sneak key (also while the module is off, so presses never pile up). */
	public void onSneakPressed() {
		if (isActive()) {
			toggled = !toggled;
		}
	}

	/** The sneak state to give the game, given whether the key is physically held. */
	public boolean sneakDown(boolean keyHeld) {
		return keyHeld || isToggled();
	}

	public boolean isToggled() {
		return toggled && isActive();
	}

	public void clear() {
		toggled = false;
	}

	@Override
	public void tick(HudContext ctx) {
		if (toggled && (!ctx.game.inWorld() || ctx.game.dead() || ctx.game.spectator())) {
			toggled = false;
		}
	}

	@Override
	protected void onDisable() {
		toggled = false;
	}

	@Override
	protected void rows(HudContext ctx, List<String[]> out) {
		if (!showStatus.on() || !(isToggled() || ctx.preview())) {
			return;
		}
		out.add(row(ctx.lang.t("hud.sneak"), ctx.lang.t("hud.sneak.toggled")));
	}
}

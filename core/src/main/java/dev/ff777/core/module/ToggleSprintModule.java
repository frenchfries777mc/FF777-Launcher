package dev.ff777.core.module;

import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.widget.HudContext;
import dev.ff777.core.widget.RowsWidget;
import java.util.List;

/**
 * Toggle sprint: pressing the sprint key once keeps it held, pressing it again releases it.
 * <p>Exactly what the vanilla "Sprint: Toggle" option does on newer versions, for every version. It only
 * follows the player's own key presses and gives the game "sprint key held"; the game's own rules for when
 * sprinting is possible (hunger, moving forward, not sneaking) still apply. Off by default.
 */
public final class ToggleSprintModule extends RowsWidget {
	public static final String ID = "togglesprint";

	private final BoolSetting showStatus = setting(new BoolSetting("showStatus", true));
	private boolean toggled;

	public ToggleSprintModule() {
		super(ID, Category.UTILITY, false, Anchor.TOP_LEFT);
	}

	/** Called for every press of the sprint key (also while the module is off, so presses never pile up). */
	public void onSprintPressed() {
		if (isActive()) {
			toggled = !toggled;
		}
	}

	/** The sprint key state to give the game, given whether the key is physically held. */
	public boolean sprintDown(boolean keyHeld) {
		return keyHeld || isToggled();
	}

	public boolean isToggled() {
		return toggled && isActive();
	}

	@Override
	public void tick(HudContext ctx) {
		if (toggled && (!ctx.game.inWorld() || ctx.game.dead())) {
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
		out.add(row(ctx.lang.t("hud.sprint"), ctx.lang.t("hud.sneak.toggled")));
	}
}

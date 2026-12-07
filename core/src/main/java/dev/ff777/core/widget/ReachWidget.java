package dev.ff777.core.widget;

import dev.ff777.core.module.Category;
import java.util.List;

/**
 * Distance of the last confirmed hit, measured from the eyes to the nearest point of the target's hitbox.
 * Display only: it does not and cannot change how far the player reaches.
 */
public final class ReachWidget extends RowsWidget {
	public ReachWidget() {
		super("reach", Category.PVP, false, Anchor.TOP_LEFT);
	}

	@Override
	protected void rows(HudContext ctx, List<String[]> out) {
		double reach = ctx.sample() ? 2.87 : ctx.session.combat.lastReach();
		String value = reach < 0 ? "-" : Fmt.decimal(reach, 2) + " m";
		out.add(row(ctx.lang.t("hud.reach"), value));
	}
}

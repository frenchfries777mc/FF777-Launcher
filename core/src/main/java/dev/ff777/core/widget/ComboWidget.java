package dev.ff777.core.widget;

import dev.ff777.core.module.Category;
import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.render.HudStyle;
import dev.ff777.core.render.Theme;
import java.util.List;

/** Hits landed in a row without being hit back (see {@link dev.ff777.core.session.CombatTracker}). */
public final class ComboWidget extends RowsWidget {
	private final BoolSetting hideWhenZero = setting(new BoolSetting("hideWhenZero", true));
	private final BoolSetting showBest = setting(new BoolSetting("showBest", false));

	public ComboWidget() {
		super("combo", Category.PVP, false, Anchor.TOP_LEFT);
	}

	@Override
	protected void rows(HudContext ctx, List<String[]> out) {
		int combo = ctx.sample() ? 3 : ctx.session.combat.combo();
		if (combo == 0 && hideWhenZero.on() && !ctx.editing) {
			return;
		}
		out.add(row(ctx.lang.t("hud.combo"), String.valueOf(combo), combo >= 3 ? Theme.GOLD_300 : HudStyle.value()));
		if (showBest.on()) {
			out.add(row(ctx.lang.t("hud.combo.best"), String.valueOf(ctx.sample() ? 5 : ctx.session.combat.bestCombo())));
		}
	}
}

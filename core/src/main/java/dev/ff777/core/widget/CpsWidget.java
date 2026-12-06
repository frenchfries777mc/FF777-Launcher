package dev.ff777.core.widget;

import dev.ff777.core.input.ClickTracker;
import java.util.List;

public final class CpsWidget extends RowsWidget {
	public CpsWidget() {
		super("cps", true, Anchor.TOP_LEFT);
	}

	@Override
	protected void rows(HudContext ctx, List<String[]> out) {
		int left = ctx.clicks.cps(ClickTracker.LEFT, ctx.nowNanos);
		int right = ctx.clicks.cps(ClickTracker.RIGHT, ctx.nowNanos);
		out.add(row(ctx.lang.t("hud.cps"), left + " | " + right));
	}
}

package dev.ff777.core.widget;

import java.util.List;

public final class PingWidget extends RowsWidget {
	public PingWidget() {
		super("ping", true, Anchor.TOP_LEFT);
	}

	@Override
	protected void rows(HudContext ctx, List<String[]> out) {
		int ping = ctx.sample() ? 24 : ctx.game.pingMs();
		out.add(row(ctx.lang.t("hud.ping"), ping < 0 ? "-" : ping + " ms"));
	}
}

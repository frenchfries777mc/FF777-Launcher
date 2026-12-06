package dev.ff777.core.widget;

import java.util.List;

public final class FpsWidget extends RowsWidget {
	public FpsWidget() {
		super("fps", true, Anchor.TOP_LEFT);
	}

	@Override
	protected void rows(HudContext ctx, List<String[]> out) {
		out.add(row(ctx.lang.t("hud.fps"), String.valueOf(ctx.game.fps())));
	}
}

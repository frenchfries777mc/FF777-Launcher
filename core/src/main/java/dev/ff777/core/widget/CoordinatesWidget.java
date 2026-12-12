package dev.ff777.core.widget;

import java.util.List;
import java.util.Locale;

public final class CoordinatesWidget extends RowsWidget {
	public CoordinatesWidget() {
		super("coordinates", true, Anchor.TOP_LEFT);
	}

	@Override
	protected void rows(HudContext ctx, List<String[]> out) {
		boolean sample = ctx.sample();
		if (!sample && dev.ff777.core.module.StreamerModule.coordsHidden()) {
			out.add(row("XYZ", dev.ff777.core.module.StreamerModule.HIDDEN));
		} else {
			out.add(row("X", format(sample ? 128.5 : ctx.game.x())));
			out.add(row("Y", format(sample ? 64.0 : ctx.game.y())));
			out.add(row("Z", format(sample ? -42.3 : ctx.game.z())));
		}
		String facing = sample ? "north" : ctx.game.facing();
		out.add(row(ctx.lang.t("hud.facing"), ctx.lang.t("dir." + facing) + " (" + axisHint(facing) + ")"));
	}

	static String format(double value) {
		return String.format(Locale.ROOT, "%.1f", value);
	}

	static String axisHint(String facing) {
		if ("north".equals(facing)) {
			return "-Z";
		}
		if ("south".equals(facing)) {
			return "+Z";
		}
		if ("east".equals(facing)) {
			return "+X";
		}
		if ("west".equals(facing)) {
			return "-X";
		}
		return "?";
	}
}

package dev.ff777.core.widget;

import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.session.GameSession;
import java.util.List;

/** Session statistics: play time, distance, blocks placed/broken, speed and deaths since joining the world. */
public final class StatsWidget extends RowsWidget {
	private final BoolSetting time = setting(new BoolSetting("showTime", true));
	private final BoolSetting distance = setting(new BoolSetting("showDistance", true));
	private final BoolSetting blocks = setting(new BoolSetting("showBlocks", true));
	private final BoolSetting speed = setting(new BoolSetting("showSpeed", true));
	private final BoolSetting deaths = setting(new BoolSetting("showDeaths", true));

	public StatsWidget() {
		super("stats", false, Anchor.TOP_LEFT);
	}

	@Override
	protected void rows(HudContext ctx, List<String[]> out) {
		GameSession s = ctx.session;
		boolean sample = ctx.sample();
		if (time.on()) {
			out.add(row(ctx.lang.t("hud.stats.time"), sample ? "12:34" : Fmt.duration(s.playNanos(ctx.nowNanos))));
		}
		if (distance.on()) {
			out.add(row(ctx.lang.t("hud.stats.distance"), sample ? "1.24 km" : Fmt.distance(s.motion.distance())));
		}
		if (blocks.on()) {
			out.add(row(ctx.lang.t("hud.stats.blocks"), sample ? "128 / 37" : s.placed() + " / " + s.broken()));
		}
		if (speed.on()) {
			String value = sample ? "7.13 / 4.32" : Fmt.decimal(s.motion.best(), 2) + " / " + Fmt.decimal(s.motion.averageMovingSpeed(), 2);
			out.add(row(ctx.lang.t("hud.stats.speed"), value));
		}
		if (deaths.on()) {
			out.add(row(ctx.lang.t("hud.stats.deaths"), sample ? "2" : String.valueOf(s.deaths())));
		}
	}
}

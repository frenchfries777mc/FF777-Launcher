package dev.ff777.core.widget;

import dev.ff777.core.module.setting.BoolSetting;
import java.util.List;

/** Where the player last died in this session, with distance and direction from where they are now. */
public final class DeathPointWidget extends RowsWidget {
	private static final String[] DIRECTIONS = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};

	private final BoolSetting hideOnArrival = setting(new BoolSetting("hideOnArrival", true));

	public DeathPointWidget() {
		super("deathpoint", true, Anchor.TOP_LEFT);
	}

	@Override
	public void tick(HudContext ctx) {
		double[] pos = ctx.session.deathPos();
		if (!isActive() || pos == null || !hideOnArrival.on() || ctx.game.dead() || !sameDimension(ctx)) {
			return;
		}
		if (horizontal(pos, ctx.game.x(), ctx.game.z()) < 4 && Math.abs(pos[1] - ctx.game.y()) < 4) {
			ctx.session.clearDeathPos();
		}
	}

	private static boolean sameDimension(HudContext ctx) {
		String d = ctx.session.deathDimension();
		return d == null || d.equals(ctx.game.dimension());
	}

	static double horizontal(double[] pos, double x, double z) {
		double dx = pos[0] - x;
		double dz = pos[2] - z;
		return Math.sqrt(dx * dx + dz * dz);
	}

	/** Compass direction (n, ne, e...) from (x, z) towards the death point; Minecraft north is -Z. */
	static String direction(double[] pos, double x, double z) {
		double angle = Math.toDegrees(Math.atan2(pos[0] - x, -(pos[2] - z)));
		int index = (int) Math.round(((angle % 360) + 360) % 360 / 45.0) % 8;
		return DIRECTIONS[index];
	}

	@Override
	protected void rows(HudContext ctx, List<String[]> out) {
		double[] pos = ctx.sample() ? new double[] {-120.5, 64, 310.5} : ctx.session.deathPos();
		if (pos == null) {
			if (ctx.editing) {
				out.add(row(ctx.lang.t("hud.death.title"), ctx.lang.t("hud.death.none")));
			}
			return;
		}
		out.add(row(ctx.lang.t("hud.death.title"), !ctx.sample() && dev.ff777.core.module.StreamerModule.coordsHidden() ? dev.ff777.core.module.StreamerModule.HIDDEN
			: Math.round(Math.floor(pos[0])) + " " + Math.round(Math.floor(pos[1])) + " " + Math.round(Math.floor(pos[2]))));
		if (ctx.sample() || sameDimension(ctx)) {
			double x = ctx.sample() ? 0 : ctx.game.x();
			double z = ctx.sample() ? 0 : ctx.game.z();
			out.add(row(ctx.lang.t("hud.death.distance"), Fmt.distance(horizontal(pos, x, z)) + " · "
				+ ctx.lang.t("hud.compass." + direction(pos, x, z))));
		} else {
			out.add(row(ctx.lang.t("hud.death.distance"), ctx.lang.t("hud.death.otherDimension")));
		}
	}
}

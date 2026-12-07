package dev.ff777.core.widget;

import com.google.gson.JsonObject;
import dev.ff777.core.module.Category;
import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.render.Theme;
import java.util.List;

/**
 * Speedometer in blocks per second with the session best and an all-time record (kept in the config).
 * Records only count ordinary movement: see {@link dev.ff777.core.session.MotionTracker}.
 */
public final class SpeedWidget extends RowsWidget {
	private static final long RECORD_HIGHLIGHT_NANOS = 3_000_000_000L;

	private final BoolSetting showBest = setting(new BoolSetting("showBest", true));
	private final BoolSetting showRecord = setting(new BoolSetting("showRecord", true));
	private double record;
	/** The record as it was before this session, so only beating an earlier record is highlighted. */
	private double previousRecord;
	private long recordAtNanos = Long.MIN_VALUE / 2;

	public SpeedWidget() {
		super("speed", Category.UTILITY, false, Anchor.TOP_LEFT);
	}

	public double record() {
		return record;
	}

	@Override
	public void tick(HudContext ctx) {
		if (!ctx.session.inWorld()) {
			previousRecord = record;
			return;
		}
		double best = ctx.session.motion.best();
		if (best > record + 1e-9) {
			// Highlight only when a record from an earlier session was beaten, not while setting the first one.
			if (previousRecord > 0 && isActive()) {
				recordAtNanos = ctx.nowNanos;
			}
			record = best;
		}
	}

	@Override
	protected void rows(HudContext ctx, List<String[]> out) {
		boolean sample = ctx.sample();
		String unit = " " + ctx.lang.t("hud.speed.unit");
		out.add(row(ctx.lang.t("hud.speed"), (sample ? "5.61" : Fmt.decimal(ctx.session.motion.speed(), 2)) + unit));
		if (showBest.on()) {
			out.add(row(ctx.lang.t("hud.speed.best"), (sample ? "7.13" : Fmt.decimal(ctx.session.motion.best(), 2)) + unit));
		}
		if (showRecord.on()) {
			boolean fresh = ctx.nowNanos - recordAtNanos < RECORD_HIGHLIGHT_NANOS;
			String value = (sample ? "8.02" : Fmt.decimal(record, 2)) + unit;
			out.add(fresh ? row(ctx.lang.t("hud.speed.record"), value, Theme.GOLD_300) : row(ctx.lang.t("hud.speed.record"), value));
		}
	}

	@Override
	public void save(JsonObject json) {
		super.save(json);
		json.addProperty("record", record);
	}

	@Override
	public void load(JsonObject json) {
		super.load(json);
		if (json.has("record") && json.get("record").isJsonPrimitive()) {
			double value = json.get("record").getAsDouble();
			// A record above the teleport threshold can only come from a hand-edited file.
			if (value > 0 && value < 50) {
				record = value;
				previousRecord = value;
			}
		}
	}
}

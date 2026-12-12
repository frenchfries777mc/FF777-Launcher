package dev.ff777.core.widget;

import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.render.Theme;
import java.util.List;

/**
 * Server ticks per second, estimated from how often the server's time update arrives (it sends one every 20
 * ticks), and a warning when nothing has arrived for a while.
 * <p>Only the arrival time of a packet every client receives is looked at; nothing is sent to the server.
 */
public final class TpsWidget extends RowsWidget {
	private static final int SAMPLES = 5;
	private static final long SECOND = 1_000_000_000L;
	/** Longer gaps are a stall or a paused game, not a tick rate. */
	private static final long MAX_INTERVAL = 5 * SECOND;
	private static final long LAG_AFTER = 2_500_000_000L;

	private final BoolSetting lagWarning = setting(new BoolSetting("lagWarning", true));
	private final long[] intervals = new long[SAMPLES];
	private int count;
	private int next;
	private long lastUpdate;

	public TpsWidget() {
		super("tps", false, Anchor.TOP_LEFT);
	}

	/** The server's time update arrived. */
	public synchronized void onTimeUpdate(long nowNanos) {
		if (lastUpdate != 0) {
			long gap = nowNanos - lastUpdate;
			if (gap > 0 && gap < MAX_INTERVAL) {
				intervals[next] = gap;
				next = (next + 1) % SAMPLES;
				count = Math.min(SAMPLES, count + 1);
			}
		}
		lastUpdate = nowNanos;
	}

	public synchronized void clear() {
		count = 0;
		next = 0;
		lastUpdate = 0;
	}

	/** Estimated ticks per second (at most 20), or -1 before two updates have arrived. */
	public synchronized double tps() {
		if (count == 0) {
			return -1;
		}
		long sum = 0;
		for (int i = 0; i < count; i++) {
			sum += intervals[i];
		}
		double average = sum / (double) count;
		return Math.min(20.0, 20.0 * SECOND / average);
	}

	/** Nanoseconds since the last update when that is long enough to call the server unresponsive, else 0. */
	public synchronized long stalledNanos(long nowNanos) {
		if (lastUpdate == 0) {
			return 0;
		}
		long gap = nowNanos - lastUpdate;
		return gap > LAG_AFTER ? gap : 0;
	}

	@Override
	public void tick(HudContext ctx) {
		if (!ctx.game.inWorld()) {
			clear();
		}
	}

	static int color(double tps) {
		return tps >= 18 ? dev.ff777.core.render.HudStyle.value() : tps >= 12 ? Theme.GOLD_300 : Theme.DANGER;
	}

	@Override
	protected void rows(HudContext ctx, List<String[]> out) {
		if (ctx.sample()) {
			out.add(row("TPS", "20.0"));
			return;
		}
		double tps = tps();
		out.add(tps < 0 ? row("TPS", "-") : row("TPS", Fmt.decimal(tps, 1), color(tps)));
		long stalled = lagWarning.on() ? stalledNanos(ctx.nowNanos) : 0;
		if (stalled > 0) {
			out.add(row(ctx.lang.t("hud.tps.lag"), Fmt.decimal(stalled / (double) SECOND, 1) + " s", Theme.DANGER));
		} else if (ctx.editing && lagWarning.on()) {
			out.add(row(ctx.lang.t("hud.tps.lag"), "0.0 s"));
		}
	}
}

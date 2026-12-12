package dev.ff777.core.widget;

import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.render.Theme;
import java.util.List;

/** A stopwatch on the HUD: one key starts it, stops it, and clears it. */
public final class StopwatchWidget extends RowsWidget {
	private final BoolSetting hideWhenIdle = setting(new BoolSetting("hideWhenIdle", false));
	private boolean running;
	private long startedAt;
	private long elapsed;

	public StopwatchWidget() {
		super("stopwatch", false, Anchor.TOP_CENTER);
	}

	/** The stopwatch key was pressed: start, then stop, then back to zero. */
	public void onKey(long nowNanos) {
		if (!isActive()) {
			return;
		}
		if (running) {
			elapsed = nowNanos - startedAt;
			running = false;
		} else if (elapsed > 0) {
			elapsed = 0;
		} else {
			startedAt = nowNanos;
			running = true;
		}
	}

	public boolean isRunning() {
		return running;
	}

	public long elapsedNanos(long nowNanos) {
		return running ? nowNanos - startedAt : elapsed;
	}

	@Override
	protected void onDisable() {
		running = false;
		elapsed = 0;
	}

	/** m:ss.cc, or h:mm:ss.cc from one hour. */
	public static String format(long nanos) {
		long centis = Math.max(0, nanos / 10_000_000L);
		long c = centis % 100;
		return Fmt.duration(nanos) + "." + (c < 10 ? "0" + c : String.valueOf(c));
	}

	@Override
	protected void rows(HudContext ctx, List<String[]> out) {
		long time = elapsedNanos(ctx.nowNanos);
		if (hideWhenIdle.on() && !running && time == 0 && !ctx.preview()) {
			return;
		}
		String label = ctx.lang.t("hud.stopwatch");
		if (running || time == 0) {
			out.add(row(label, format(time)));
		} else {
			out.add(row(label, format(time), Theme.GOLD_300));
		}
	}
}

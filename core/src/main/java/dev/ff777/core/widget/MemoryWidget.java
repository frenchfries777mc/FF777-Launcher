package dev.ff777.core.widget;

import dev.ff777.core.module.setting.ChoiceSetting;
import dev.ff777.core.render.Theme;
import java.util.List;

/** Java memory in use out of what the game may use (like the F3 "Mem" line), gold above 80%, red above 90%. */
public final class MemoryWidget extends RowsWidget {
	private final ChoiceSetting format = setting(new ChoiceSetting("format", "both", "both", "percent", "mb"));

	public MemoryWidget() {
		super("memory", false, Anchor.TOP_LEFT);
	}

	@Override
	protected void rows(HudContext ctx, List<String[]> out) {
		Runtime rt = Runtime.getRuntime();
		long max = rt.maxMemory();
		long used = rt.totalMemory() - rt.freeMemory();
		out.add(text(ctx, used, max));
	}

	String[] text(HudContext ctx, long used, long max) {
		long usedMb = used / (1024 * 1024);
		long maxMb = max == Long.MAX_VALUE ? -1 : max / (1024 * 1024);
		int percent = maxMb > 0 ? (int) Math.round(used * 100.0 / max) : -1;
		String value;
		if (format.is("percent") && percent >= 0) {
			value = percent + "%";
		} else if (format.is("mb") || percent < 0) {
			value = usedMb + (maxMb > 0 ? " / " + maxMb : "") + " MB";
		} else {
			value = percent + "% (" + usedMb + " / " + maxMb + " MB)";
		}
		String label = ctx.lang.t("hud.memory");
		if (percent >= 90) {
			return row(label, value, Theme.DANGER);
		}
		if (percent >= 80) {
			return row(label, value, Theme.GOLD_300);
		}
		return row(label, value);
	}
}

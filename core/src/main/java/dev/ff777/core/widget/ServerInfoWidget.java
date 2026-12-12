package dev.ff777.core.widget;

import dev.ff777.core.module.setting.BoolSetting;
import java.util.List;

/** Server address, players online (tab list) and time since joining. */
public final class ServerInfoWidget extends RowsWidget {
	private final BoolSetting showAddress = setting(new BoolSetting("showAddress", true));
	private final BoolSetting showPlayers = setting(new BoolSetting("showPlayers", true));
	private final BoolSetting showTime = setting(new BoolSetting("showTime", true));

	public ServerInfoWidget() {
		super("serverinfo", false, Anchor.TOP_LEFT);
	}

	@Override
	protected void rows(HudContext ctx, List<String[]> out) {
		boolean sample = ctx.sample();
		String address = sample ? "play.example.net" : ctx.game.serverAddress();
		if (showAddress.on()) {
			out.add(row(ctx.lang.t("hud.server.address"), address == null ? ctx.lang.t("hud.server.single") : dev.ff777.core.module.StreamerModule.serverHidden() && !sample ? dev.ff777.core.module.StreamerModule.HIDDEN : address));
		}
		if (showPlayers.on()) {
			int players = sample ? 42 : ctx.game.playerCount();
			out.add(row(ctx.lang.t("hud.server.players"), players < 0 ? "-" : String.valueOf(players)));
		}
		if (showTime.on()) {
			out.add(row(ctx.lang.t("hud.server.time"), Fmt.duration(sample ? 754_000_000_000L : ctx.session.playNanos(ctx.nowNanos))));
		}
	}
}

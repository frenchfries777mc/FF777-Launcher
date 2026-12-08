package dev.ff777.core.widget;

import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.render.Theme;
import java.util.List;

/** Light level and biome at the player's feet, the same values as the F3 screen. */
public final class EnvironmentWidget extends RowsWidget {
	private final BoolSetting showLight = setting(new BoolSetting("showLight", true));
	private final BoolSetting showBiome = setting(new BoolSetting("showBiome", true));

	public EnvironmentWidget() {
		super("environment", true, Anchor.TOP_LEFT);
	}

	@Override
	protected void rows(HudContext ctx, List<String[]> out) {
		boolean sample = ctx.sample();
		if (showLight.on()) {
			int block = sample ? 7 : ctx.game.blockLight();
			int sky = sample ? 15 : ctx.game.skyLight();
			if (block >= 0) {
				String value = block + (sky >= 0 ? " (" + ctx.lang.t("hud.env.sky", sky) + ")" : "");
				// Block light 0 is where monsters can spawn in the dark on current versions.
				out.add(block == 0 ? row(ctx.lang.t("hud.env.light"), value, Theme.GOLD_300) : row(ctx.lang.t("hud.env.light"), value));
			}
		}
		if (showBiome.on()) {
			String biome = sample ? ctx.lang.t("hud.env.sampleBiome") : ctx.game.biome();
			if (biome != null && !biome.isEmpty()) {
				out.add(row(ctx.lang.t("hud.env.biome"), biome));
			}
		}
	}
}

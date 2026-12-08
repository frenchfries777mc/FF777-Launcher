package dev.ff777.core.module;

import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.module.setting.ChoiceSetting;
import dev.ff777.core.module.setting.ColorSetting;
import dev.ff777.core.module.setting.IntSetting;
import dev.ff777.core.module.setting.Setting;
import dev.ff777.core.render.HudStyle;
import dev.ff777.core.render.Theme;
import dev.ff777.core.widget.HudContext;

/** One look for every HUD widget: theme, background opacity, text shadow, rounded corners and a gold border. */
public final class HudStyleModule extends Module {
	public static final String ID = "hudstyle";

	private final ChoiceSetting theme = setting(new ChoiceSetting("theme", "ff777", "ff777", "dark", "light", "gold", "custom"));
	private final IntSetting opacity = setting(new IntSetting("opacity", 60, 0, 100).format(new IntSetting.Format() {
		@Override
		public String format(int value) {
			return value + "%";
		}
	}));
	private final BoolSetting shadow = setting(new BoolSetting("shadow", false));
	private final BoolSetting rounded = setting(new BoolSetting("rounded", false));
	private final BoolSetting border = setting(new BoolSetting("border", false));
	private final ColorSetting panelColor = setting(new ColorSetting("panelColor", Theme.BLUE_900));
	private final ColorSetting labelColor = setting(new ColorSetting("labelColor", Theme.BLUE_300));
	private final ColorSetting valueColor = setting(new ColorSetting("valueColor", Theme.WHITE));

	public HudStyleModule() {
		super(ID, Category.HUD, true);
		Setting.Visibility custom = new Setting.Visibility() {
			@Override
			public boolean visible() {
				return theme.is("custom");
			}
		};
		panelColor.visibleWhen(custom);
		labelColor.visibleWhen(custom);
		valueColor.visibleWhen(custom);
	}

	@Override
	protected void onEnable() {
		apply();
	}

	@Override
	protected void onDisable() {
		HudStyle.reset();
	}

	@Override
	public void tick(HudContext ctx) {
		if (isActive()) {
			apply();
		}
	}

	@Override
	public void reset() {
		super.reset();
		apply();
	}

	/** Pushes the current settings to {@link HudStyle}. Cheap; called every tick so edits show at once. */
	public void apply() {
		if (!isActive()) {
			HudStyle.reset();
			return;
		}
		int panelBase;
		int label;
		int value;
		int pressed;
		int keyText;
		int keyTextPressed;
		String t = theme.get();
		if ("dark".equals(t)) {
			panelBase = 0xFF000000;
			label = 0xFFB0B8C4;
			value = Theme.WHITE;
			pressed = Theme.WHITE;
			keyText = Theme.WHITE;
			keyTextPressed = 0xFF000000;
		} else if ("light".equals(t)) {
			panelBase = Theme.WHITE;
			label = Theme.BLUE_700;
			value = Theme.INK;
			pressed = Theme.BLUE_500;
			keyText = Theme.INK;
			keyTextPressed = Theme.WHITE;
		} else if ("gold".equals(t)) {
			panelBase = Theme.BLUE_900;
			label = Theme.GOLD_300;
			value = Theme.WHITE;
			pressed = Theme.GOLD_300;
			keyText = Theme.WHITE;
			keyTextPressed = Theme.INK;
		} else if ("custom".equals(t)) {
			panelBase = panelColor.argb();
			label = labelColor.argb();
			value = valueColor.argb();
			pressed = valueColor.argb();
			keyText = valueColor.argb();
			keyTextPressed = Theme.withAlpha(panelColor.argb(), 0xFF);
		} else {
			panelBase = Theme.BLUE_900;
			label = Theme.BLUE_300;
			value = Theme.WHITE;
			pressed = Theme.WHITE;
			keyText = Theme.WHITE;
			keyTextPressed = Theme.INK;
		}
		int alpha = Math.round(opacity.value() * 255 / 100f);
		HudStyle.set(Theme.withAlpha(panelBase, alpha), Theme.withAlpha(panelBase, Math.round(alpha * 0.89f)),
				Theme.withAlpha(pressed, 0xE6), label, value, keyText, keyTextPressed,
				border.on() ? Theme.GOLD_500 : 0, shadow.on(), rounded.on());
	}
}

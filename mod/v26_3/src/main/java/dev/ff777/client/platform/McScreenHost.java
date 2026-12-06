package dev.ff777.client.platform;

import dev.ff777.core.ui.ScreenHost;
import dev.ff777.core.ui.UiScreen;
import net.minecraft.client.Minecraft;

public final class McScreenHost implements ScreenHost {
	@Override
	public void open(UiScreen screen) {
		Minecraft.getInstance().gui.setScreen(new CoreScreen(screen));
	}

	@Override
	public void close() {
		Minecraft.getInstance().gui.setScreen(null);
	}
}

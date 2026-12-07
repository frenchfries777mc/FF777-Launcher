package dev.ff777.client.platform;

import dev.ff777.core.ui.ScreenHost;
import dev.ff777.core.ui.UiScreen;
import net.minecraft.client.MinecraftClient;

public final class McScreenHost implements ScreenHost {
	@Override
	public void open(UiScreen screen) {
		MinecraftClient.getInstance().setScreen(new CoreScreen(screen));
	}

	@Override
	public void close() {
		MinecraftClient.getInstance().setScreen(null);
	}
}

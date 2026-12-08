package dev.ff777.client.mixin;

import dev.ff777.client.platform.McCanvas;
import dev.ff777.core.FF777Core;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tab list ping as a number instead of bars. */
@Mixin(PlayerTabOverlay.class)
public abstract class PlayerTabOverlayMixin {
	@Inject(method = "extractPingIcon", at = @At("HEAD"), cancellable = true)
	private void ff777$pingNumber(GuiGraphicsExtractor graphics, int width, int x, int y, PlayerInfo info, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		if (core != null && core.tabPing().render(new McCanvas(graphics, Minecraft.getInstance().font), x + width, y, info.getLatency())) {
			ci.cancel();
		}
	}
}

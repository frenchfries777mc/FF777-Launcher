package dev.ff777.client.mixin;

import dev.ff777.client.platform.McCanvas;
import dev.ff777.core.FF777Core;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tab list ping as a number instead of bars. */
@Mixin(PlayerListHud.class)
abstract class PlayerListHudMixin {
	@Inject(method = "renderLatencyIcon", at = @At("HEAD"), cancellable = true)
	private void ff777$pingNumber(int width, int x, int y, PlayerListEntry entry, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		if (core != null && core.tabPing().render(new McCanvas(MinecraftClient.getInstance().textRenderer), x + width, y, entry.getLatency())) {
			ci.cancel();
		}
	}
}

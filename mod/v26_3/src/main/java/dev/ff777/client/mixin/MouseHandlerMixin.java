package dev.ff777.client.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.ff777.client.platform.Buttons;
import dev.ff777.core.FF777Core;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
	@Inject(method = "onButton", at = @At("HEAD"))
	private void ff777$countClicks(long window, MouseButtonInfo info, int action, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		if (core != null && action == InputConstants.PRESS) {
			core.onMousePress(Buttons.toCore(info.button()), Minecraft.getInstance().gui.screen() != null);
		}
	}

	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void ff777$zoomScroll(long window, double xOffset, double yOffset, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		if (core != null && Minecraft.getInstance().gui.screen() == null && core.onScroll(yOffset)) {
			ci.cancel();
		}
	}
}

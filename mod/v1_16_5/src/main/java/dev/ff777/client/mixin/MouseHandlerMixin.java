package dev.ff777.client.mixin;

import dev.ff777.core.FF777Core;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
	@Inject(method = "onPress", at = @At("HEAD"))
	private void ff777$countClicks(long window, int button, int action, int mods, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		if (core != null && action == GLFW.GLFW_PRESS && button <= GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
			// GLFW numbering (left 0, right 1, middle 2) is the same as core's.
			core.onMousePress(button, Minecraft.getInstance().screen != null);
		}
	}

	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void ff777$zoomScroll(long window, double xOffset, double yOffset, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		if (core != null && Minecraft.getInstance().screen == null && core.onScroll(yOffset)) {
			ci.cancel();
		}
	}
}

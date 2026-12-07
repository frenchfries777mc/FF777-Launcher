package dev.ff777.client.mixin;

import dev.ff777.core.FF777Core;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
abstract class ScreenMixin {
	/** Mouse presses while a screen is open (counted separately by core). */
	@Inject(method = "handleMouse", at = @At("HEAD"))
	private void ff777$countClicks(CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		int button = Mouse.getEventButton();
		if (core != null && Mouse.getEventButtonState() && button >= 0 && button <= 2) {
			core.onMousePress(button, true);
		}
	}
}

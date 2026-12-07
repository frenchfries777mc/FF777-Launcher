package dev.ff777.client.mixin;

import dev.ff777.core.FF777Core;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * An "FF777" button on the pause menu: a way into the menu that does not depend on the keyboard (some keyboards,
 * input methods or other mods keep Right Shift from reaching the game).
 */
@Mixin(GameMenuScreen.class)
abstract class GameMenuScreenMixin extends Screen {
	@Unique
	private static final int FF777_BUTTON_ID = 777;

	@Inject(method = "init", at = @At("TAIL"))
	private void ff777$addButton(CallbackInfo ci) {
		buttons.add(new ButtonWidget(FF777_BUTTON_ID, 8, 8, 64, 20, "FF777"));
	}

	@Inject(method = "buttonClicked", at = @At("HEAD"), cancellable = true)
	private void ff777$onButton(ButtonWidget button, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		if (button.id == FF777_BUTTON_ID && core != null) {
			core.openMenu();
			ci.cancel();
		}
	}
}

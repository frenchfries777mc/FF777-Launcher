package dev.ff777.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ff777.client.FF777Client;
import dev.ff777.core.FF777Core;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerInventory;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 1.8.9 polls input inside the client tick; FF777 watches the same events there. */
@Mixin(MinecraftClient.class)
abstract class MinecraftClientMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void ff777$endTick(CallbackInfo ci) {
		FF777Client.onEndTick((MinecraftClient) (Object) this);
	}

	/** Mouse presses in the world (screens get theirs in ScreenMixin). */
	@Inject(method = "tick", at = @At(value = "INVOKE", ordinal = 0,
		target = "Lnet/minecraft/client/option/KeyBinding;setKeyPressed(IZ)V"))
	private void ff777$countClicks(CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		int button = Mouse.getEventButton();
		if (core != null && Mouse.getEventButtonState() && button >= 0 && button <= 2) {
			core.onMousePress(button, false);
		}
	}

	@WrapOperation(method = "tick", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/entity/player/PlayerInventory;scrollInHotbar(I)V"))
	private void ff777$zoomScroll(PlayerInventory inventory, int amount, Operation<Void> original) {
		FF777Core core = FF777Core.get();
		if (core == null || !core.onScroll(Math.signum(amount))) {
			original.call(inventory, amount);
		}
	}
}

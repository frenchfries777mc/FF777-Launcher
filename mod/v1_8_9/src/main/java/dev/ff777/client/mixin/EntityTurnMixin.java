package dev.ff777.client.mixin;

import dev.ff777.core.FF777Core;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class EntityTurnMixin {
	/** Free look: mouse movement turns only the camera; the player's rotation (what the server sees) stays. */
	@Inject(method = "increaseTransforms", at = @At("HEAD"), cancellable = true)
	private void ff777$freeLook(float yaw, float pitch, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		// Same 0.15 degrees per unit as vanilla; 1.8.9 subtracts the pitch delta.
		if (core != null && (Object) this == MinecraftClient.getInstance().player && core.freeLook().turn(yaw * 0.15f, -pitch * 0.15f)) {
			ci.cancel();
		}
	}
}

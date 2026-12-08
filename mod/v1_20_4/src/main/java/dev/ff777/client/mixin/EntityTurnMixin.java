package dev.ff777.client.mixin;

import dev.ff777.core.FF777Core;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class EntityTurnMixin {
	/** Free look: mouse movement turns only the camera; the player's rotation (what the server sees) stays. */
	@Inject(method = "turn", at = @At("HEAD"), cancellable = true)
	private void ff777$freeLook(double yRot, double xRot, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		// Same 0.15 degrees per unit as vanilla turn().
		if (core != null && (Object) this == Minecraft.getInstance().player && core.freeLook().turn((float) yRot * 0.15f, (float) xRot * 0.15f)) {
			ci.cancel();
		}
	}
}

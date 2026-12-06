package dev.ff777.client.mixin;

import dev.ff777.client.FF777Client;
import dev.ff777.core.FF777Core;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
abstract class CameraMixin {
	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void ff777$zoom(float partialTick, CallbackInfoReturnable<Float> cir) {
		FF777Core core = FF777Core.get();
		if (core == null) {
			return;
		}
		float multiplier = core.fovMultiplier(FF777Client.zoomKeyDown());
		if (multiplier != 1f) {
			cir.setReturnValue(cir.getReturnValueF() * multiplier);
		}
	}
}

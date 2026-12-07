package dev.ff777.client.mixin;

import dev.ff777.client.FF777Client;
import dev.ff777.core.FF777Core;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	/** Zoom: only the world FOV (changingFov = true), never the held-item FOV. */
	@Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
	private void ff777$zoom(float tickDelta, boolean changingFov, CallbackInfoReturnable<Float> cir) {
		FF777Core core = FF777Core.get();
		if (core == null || !changingFov) {
			return;
		}
		float multiplier = core.fovMultiplier(FF777Client.zoomKeyDown());
		if (multiplier != 1f) {
			cir.setReturnValue(cir.getReturnValueF() * multiplier);
		}
	}
}

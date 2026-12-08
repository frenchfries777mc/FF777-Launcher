package dev.ff777.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.ff777.client.FF777Client;
import dev.ff777.core.FF777Core;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Camera.class)
abstract class FreeLookCameraMixin {
	@ModifyExpressionValue(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewYRot(F)F"))
	private float ff777$freeLookYaw(float original) {
		return FF777Client.freeLookCamera() ? FF777Core.get().freeLook().yaw() : original;
	}

	@ModifyExpressionValue(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewXRot(F)F"))
	private float ff777$freeLookPitch(float original) {
		return FF777Client.freeLookCamera() ? FF777Core.get().freeLook().pitch() : original;
	}
}

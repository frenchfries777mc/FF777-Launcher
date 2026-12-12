package dev.ff777.client.mixin;

import dev.ff777.client.FF777Client;
import dev.ff777.core.FF777Core;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.injection.Redirect;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.objectweb.asm.Opcodes;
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

	// Free look: the camera uses its own angles; the player (and what the server sees) keeps its rotation.
	@Redirect(method = "transformCamera", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;yaw:F", opcode = Opcodes.GETFIELD))
	private float ff777$freeLookYaw(Entity entity) {
		return FF777Client.freeLookCamera(entity) ? FF777Core.get().freeLook().yaw() : entity.yaw;
	}

	@Redirect(method = "transformCamera", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;prevYaw:F", opcode = Opcodes.GETFIELD))
	private float ff777$freeLookPrevYaw(Entity entity) {
		return FF777Client.freeLookCamera(entity) ? FF777Core.get().freeLook().yaw() : entity.prevYaw;
	}

	@Redirect(method = "transformCamera", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;pitch:F", opcode = Opcodes.GETFIELD))
	private float ff777$freeLookPitch(Entity entity) {
		return FF777Client.freeLookCamera(entity) ? FF777Core.get().freeLook().pitch() : entity.pitch;
	}

	@Redirect(method = "transformCamera", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;prevPitch:F", opcode = Opcodes.GETFIELD))
	private float ff777$freeLookPrevPitch(Entity entity) {
		return FF777Client.freeLookCamera(entity) ? FF777Core.get().freeLook().pitch() : entity.prevPitch;
	}

	/** Fullbright: the lightmap is built with a higher gamma; the player's own option is not changed. */
	@ModifyExpressionValue(method = "updateLightmap", at = @At(value = "FIELD", target = "Lnet/minecraft/client/option/GameOptions;gamma:F", opcode = Opcodes.GETFIELD))
	private float ff777$fullbright(float original) {
		FF777Core core = FF777Core.get();
		return core == null ? original : core.fullbright().gamma(original);
	}
}

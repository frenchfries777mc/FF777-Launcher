package dev.ff777.client.mixin;

import dev.ff777.core.FF777Core;
import net.minecraft.client.particle.ParticleManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleManager.class)
abstract class ParticleManagerMixin {
	/** Particles: no block breaking particles (the block still breaks and sounds the same). */
	@Inject(method = {"addBlockBreakParticles", "addBlockBreakingParticles"}, at = @At("HEAD"), cancellable = true)
	private void ff777$hideBlockBreak(CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		if (core != null && core.particles().hideBlockBreak()) {
			ci.cancel();
		}
	}
}

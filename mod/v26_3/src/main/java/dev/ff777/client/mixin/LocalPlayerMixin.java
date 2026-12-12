package dev.ff777.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ff777.core.FF777Core;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
	/** Particles: draw the critical-hit particles of a hit more than once. */
	@WrapOperation(method = "crit", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleEngine;createTrackingEmitter(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/particles/ParticleOptions;)V"))
	private void ff777$moreCrit(ParticleEngine engine, Entity entity, ParticleOptions particle, Operation<Void> original) {
		FF777Core core = FF777Core.get();
		for (int i = core == null ? 1 : core.particles().critTimes(); i > 0; i--) {
			original.call(engine, entity, particle);
		}
	}

	@WrapOperation(method = "magicCrit", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleEngine;createTrackingEmitter(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/particles/ParticleOptions;)V"))
	private void ff777$moreEnchant(ParticleEngine engine, Entity entity, ParticleOptions particle, Operation<Void> original) {
		FF777Core core = FF777Core.get();
		for (int i = core == null ? 1 : core.particles().enchantTimes(); i > 0; i--) {
			original.call(engine, entity, particle);
		}
	}
}

package dev.ff777.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ff777.core.FF777Core;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.particle.ParticleType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientPlayerEntity.class)
abstract class ClientPlayerEntityMixin {
	/** Toggle sprint: the sprint key counts as held while toggled. Only the sprint key is touched. */
	@WrapOperation(method = "tickMovement", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/option/KeyBinding;isPressed()Z"))
	private boolean ff777$toggleSprint(KeyBinding key, Operation<Boolean> original) {
		boolean down = original.call(key);
		FF777Core core = FF777Core.get();
		return core != null && key == MinecraftClient.getInstance().options.sprintKey ? core.toggleSprint().sprintDown(down) : down;
	}

	/** Particles: draw the critical-hit particles of a hit more than once. */
	@WrapOperation(method = "addCritParticles", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/particle/ParticleManager;addEmitter(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/particle/ParticleType;)V"))
	private void ff777$moreCrit(ParticleManager manager, Entity entity, ParticleType particle, Operation<Void> original) {
		FF777Core core = FF777Core.get();
		for (int i = core == null ? 1 : core.particles().critTimes(); i > 0; i--) {
			original.call(manager, entity, particle);
		}
	}

	@WrapOperation(method = "addEnchantedHitParticles", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/particle/ParticleManager;addEmitter(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/particle/ParticleType;)V"))
	private void ff777$moreEnchant(ParticleManager manager, Entity entity, ParticleType particle, Operation<Void> original) {
		FF777Core core = FF777Core.get();
		for (int i = core == null ? 1 : core.particles().enchantTimes(); i > 0; i--) {
			original.call(manager, entity, particle);
		}
	}
}

package dev.ff777.client.mixin;

import dev.ff777.core.FF777Core;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observes the player's own attacks and block breaking. Nothing is changed or cancelled. */
@Mixin(MultiPlayerGameMode.class)
abstract class MultiPlayerGameModeMixin {
	@Inject(method = "attack", at = @At("HEAD"))
	private void ff777$observeAttack(Player player, Entity target, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		if (core != null && player == Minecraft.getInstance().player && target != null) {
			// Reach is measured like the game does: from the eyes to the nearest point of the hitbox.
			double distance = Math.sqrt(target.getBoundingBox().distanceToSqr(player.getEyePosition()));
			core.onAttack(target, distance);
		}
	}

	@Inject(method = "destroyBlock", at = @At("RETURN"))
	private void ff777$observeBreak(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		FF777Core core = FF777Core.get();
		if (core != null && cir.getReturnValueZ()) {
			core.onBlockBroken();
		}
	}
}

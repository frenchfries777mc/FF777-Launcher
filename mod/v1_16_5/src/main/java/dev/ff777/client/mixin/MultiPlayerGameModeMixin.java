package dev.ff777.client.mixin;

import dev.ff777.core.FF777Core;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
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
			core.onAttack(target, Math.sqrt(distanceToSqr(target.getBoundingBox(), player.getEyePosition(1f))));
		}
	}

	@Inject(method = "destroyBlock", at = @At("RETURN"))
	private void ff777$observeBreak(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		FF777Core core = FF777Core.get();
		if (core != null && cir.getReturnValueZ()) {
			core.onBlockBroken();
		}
	}

	/** AABB.distanceToSqr(Vec3) only exists from 1.17 on. */
	private static double distanceToSqr(AABB box, Vec3 point) {
		double dx = Math.max(Math.max(box.minX - point.x, point.x - box.maxX), 0);
		double dy = Math.max(Math.max(box.minY - point.y, point.y - box.maxY), 0);
		double dz = Math.max(Math.max(box.minZ - point.z, point.z - box.maxZ), 0);
		return dx * dx + dy * dy + dz * dz;
	}
}

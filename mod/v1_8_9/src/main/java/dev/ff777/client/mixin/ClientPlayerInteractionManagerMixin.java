package dev.ff777.client.mixin;

import dev.ff777.core.FF777Core;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observes the player's own attacks and block breaking. Nothing is changed or cancelled. */
@Mixin(ClientPlayerInteractionManager.class)
abstract class ClientPlayerInteractionManagerMixin {
	@Inject(method = "attackEntity", at = @At("HEAD"))
	private void ff777$observeAttack(PlayerEntity player, Entity target, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		if (core != null && player == MinecraftClient.getInstance().player && target != null) {
			// Reach is measured from the eyes to the nearest point of the hitbox.
			core.onAttack(target, Math.sqrt(distanceToSqr(target.getBoundingBox(), player.getCameraPosVec(1f))));
		}
	}

	@Inject(method = "breakBlock", at = @At("RETURN"))
	private void ff777$observeBreak(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
		FF777Core core = FF777Core.get();
		if (core != null && cir.getReturnValueZ()) {
			core.onBlockBroken();
		}
	}

	private static double distanceToSqr(Box box, Vec3d point) {
		double dx = Math.max(Math.max(box.minX - point.x, point.x - box.maxX), 0);
		double dy = Math.max(Math.max(box.minY - point.y, point.y - box.maxY), 0);
		double dz = Math.max(Math.max(box.minZ - point.z, point.z - box.maxZ), 0);
		return dx * dx + dy * dy + dz * dz;
	}
}

package dev.ff777.client.mixin;

import dev.ff777.core.FF777Core;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Counts blocks the player places (the client places them locally first, through this method). */
@Mixin(BlockItem.class)
abstract class BlockItemMixin {
	@Inject(method = "use", at = @At("RETURN"))
	private void ff777$observePlace(ItemStack stack, PlayerEntity player, World world, BlockPos pos, Direction direction,
			float facingX, float facingY, float facingZ, CallbackInfoReturnable<Boolean> cir) {
		FF777Core core = FF777Core.get();
		if (core != null && world.isClient && player == MinecraftClient.getInstance().player && cir.getReturnValueZ()) {
			core.onBlockPlaced();
		}
	}
}

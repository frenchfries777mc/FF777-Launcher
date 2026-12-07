package dev.ff777.client.mixin;

import dev.ff777.core.FF777Core;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Counts blocks the player places. The client places a block locally (prediction) through this method,
 * so only real placements count, not right-clicks that open a chest.
 */
@Mixin(BlockItem.class)
abstract class BlockItemMixin {
	@Inject(method = "place", at = @At("RETURN"))
	private void ff777$observePlace(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> cir) {
		FF777Core core = FF777Core.get();
		if (core != null && context.getLevel().isClientSide() && context.getPlayer() == Minecraft.getInstance().player
			&& cir.getReturnValue() != null && cir.getReturnValue().consumesAction()) {
			core.onBlockPlaced();
		}
	}
}

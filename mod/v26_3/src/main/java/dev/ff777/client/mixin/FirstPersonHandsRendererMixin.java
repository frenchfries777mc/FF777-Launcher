package dev.ff777.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ff777.core.FF777Core;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class FirstPersonHandsRendererMixin {
	/** Low shield: a held shield is drawn lower in first person. */
	@Inject(method = "submitArmWithItem", at = @At("HEAD"))
	private void ff777$lowShield(PlayerRenderState player, FirstPersonHandsAndItemsRenderState hands, float partialTick, float pitch, InteractionHand hand, float swing,
			ItemStack stack, float equip, PoseStack poseStack, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		poseStack.pushPose();
		if (core != null && stack.is(Items.SHIELD)) {
			poseStack.translate(0.0f, -core.overlays().shieldOffset(), 0.0f);
		}
	}

	@Inject(method = "submitArmWithItem", at = @At("RETURN"))
	private void ff777$lowShieldEnd(PlayerRenderState player, FirstPersonHandsAndItemsRenderState hands, float partialTick, float pitch, InteractionHand hand, float swing,
			ItemStack stack, float equip, PoseStack poseStack, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		poseStack.popPose();
	}
}

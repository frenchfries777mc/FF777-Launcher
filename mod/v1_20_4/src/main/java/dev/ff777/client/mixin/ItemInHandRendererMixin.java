package dev.ff777.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ff777.core.FF777Core;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {
	/** Low shield: a held shield is drawn lower in first person. */
	@Inject(method = "renderArmWithItem", at = @At("HEAD"))
	private void ff777$lowShield(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand, float swing, ItemStack stack, float equip,
			PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		poseStack.pushPose();
		if (core != null && stack.getItem() == Items.SHIELD) {
			poseStack.translate(0.0, -core.overlays().shieldOffset(), 0.0);
		}
	}

	@Inject(method = "renderArmWithItem", at = @At("RETURN"))
	private void ff777$lowShieldEnd(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand, float swing, ItemStack stack, float equip,
			PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
		poseStack.popPose();
	}

	/** Old animations: the held item does not dip during the attack cooldown. */
	@ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getAttackStrengthScale(F)F"))
	private float ff777$noCooldownDip(float original) {
		FF777Core core = FF777Core.get();
		return core != null && core.oldAnimations().noCooldownDip() ? 1f : original;
	}
}

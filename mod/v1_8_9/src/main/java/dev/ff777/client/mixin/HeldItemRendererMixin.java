package dev.ff777.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.platform.GlStateManager;
import dev.ff777.core.FF777Core;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.item.HeldItemRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
abstract class HeldItemRendererMixin {
	/** Low fire: the fire overlay is drawn lower on the screen. */
	@Inject(method = "renderFireOverlay", at = @At("HEAD"))
	private void ff777$lowFire(float tickDelta, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		GlStateManager.pushMatrix();
		GlStateManager.translate(0f, core == null ? 0f : -core.overlays().fireOffset(), 0f);
	}

	@Inject(method = "renderFireOverlay", at = @At("RETURN"))
	private void ff777$lowFireEnd(float tickDelta, CallbackInfo ci) {
		GlStateManager.popMatrix();
	}

	/**
	 * Old animations (1.7): while blocking, eating or drawing a bow, 1.8 draws the item without the swing
	 * (swing argument 0). Give it the real swing progress so hits are visible in first person.
	 */
	@WrapOperation(method = "renderArmHoldingItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/item/HeldItemRenderer;applyEquipAndSwingOffset(FF)V"))
	private void ff777$blockHit(HeldItemRenderer renderer, float equip, float swing, Operation<Void> original, @Local(argsOnly = true) float tickDelta) {
		FF777Core core = FF777Core.get();
		MinecraftClient mc = MinecraftClient.getInstance();
		if (swing == 0f && core != null && core.oldAnimations().blockHit() && mc.player != null) {
			swing = mc.player.getHandSwingProgress(tickDelta);
		}
		original.call(renderer, equip, swing);
	}
}

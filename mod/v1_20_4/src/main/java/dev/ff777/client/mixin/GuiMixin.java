package dev.ff777.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.ff777.client.platform.McCanvas;
import dev.ff777.core.FF777Core;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
abstract class GuiMixin {
	/**
	 * Swaps only the crosshair image. The game still decides when a crosshair is drawn (first person,
	 * spectator rules, F3 crosshair) and still draws its own attack indicator below it.
	 */
	@WrapOperation(method = "renderCrosshair", at = @At(value = "INVOKE", ordinal = 0,
		target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V"))
	private void ff777$customCrosshair(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height,
			Operation<Void> original) {
		FF777Core core = FF777Core.get();
		if (core == null) {
			original.call(graphics, sprite, x, y, width, height);
			return;
		}
		// Vanilla draws its crosshair with an inverting blend; the custom one uses its own colors.
		RenderSystem.defaultBlendFunc();
		boolean drawn = core.renderCrosshair(new McCanvas(graphics, Minecraft.getInstance().font), x + width / 2, y + height / 2);
		graphics.flush();
		if (!drawn) {
			RenderSystem.blendFuncSeparate(
				com.mojang.blaze3d.platform.GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR,
				com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR,
				com.mojang.blaze3d.platform.GlStateManager.SourceFactor.ONE,
				com.mojang.blaze3d.platform.GlStateManager.DestFactor.ZERO);
			original.call(graphics, sprite, x, y, width, height);
		}
	}

	/** The effects widget can stand in for the vanilla effect icons in the top-right corner. */
	@Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true)
	private void ff777$hideVanillaEffects(GuiGraphics graphics, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		if (core != null && core.hideVanillaEffects()) {
			ci.cancel();
		}
	}
}

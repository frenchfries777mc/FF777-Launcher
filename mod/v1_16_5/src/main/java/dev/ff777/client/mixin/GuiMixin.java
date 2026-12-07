package dev.ff777.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ff777.client.platform.McCanvas;
import dev.ff777.core.FF777Core;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiComponent;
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
		target = "Lnet/minecraft/client/gui/Gui;blit(Lcom/mojang/blaze3d/vertex/PoseStack;IIIIII)V"))
	private void ff777$customCrosshair(Gui gui, PoseStack pose, int x, int y, int u, int v, int width, int height,
			Operation<Void> original) {
		FF777Core core = FF777Core.get();
		if (core == null) {
			original.call(gui, pose, x, y, u, v, width, height);
			return;
		}
		// Vanilla draws its crosshair with an inverting blend; the custom one uses its own colors.
		RenderSystem.defaultBlendFunc();
		boolean drawn = core.renderCrosshair(new McCanvas(pose, Minecraft.getInstance().font), x + width / 2, y + height / 2);
		// Back to vanilla's state for the crosshair and the attack indicator drawn after it.
		Minecraft.getInstance().getTextureManager().bind(GuiComponent.GUI_ICONS_LOCATION);
		RenderSystem.enableBlend();
		RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR, GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR,
			GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
		if (!drawn) {
			original.call(gui, pose, x, y, u, v, width, height);
		}
	}

	/** The effects widget can stand in for the vanilla effect icons in the top-right corner. */
	@Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true)
	private void ff777$hideVanillaEffects(PoseStack pose, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		if (core != null && core.hideVanillaEffects()) {
			ci.cancel();
		}
	}
}

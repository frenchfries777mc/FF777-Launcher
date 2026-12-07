package dev.ff777.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.GlStateManager;
import dev.ff777.client.platform.McCanvas;
import dev.ff777.core.FF777Core;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
abstract class InGameHudMixin {
	/** FF777's HUD, drawn after the vanilla HUD. Hidden with F1 and on the F3 screen. */
	@Inject(method = "render", at = @At("TAIL"))
	private void ff777$renderHud(float tickDelta, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		MinecraftClient mc = MinecraftClient.getInstance();
		if (core == null || mc.options.hudHidden || mc.options.debugEnabled) {
			return;
		}
		GlStateManager.enableBlend();
		GlStateManager.blendFuncSeparate(770, 771, 1, 0);
		core.renderHud(new McCanvas(mc.textRenderer));
		GlStateManager.color(1f, 1f, 1f, 1f);
	}

	/**
	 * Swaps only the crosshair image. The game still decides when a crosshair is drawn
	 * (first person, spectator rules, F3).
	 */
	@WrapOperation(method = "render", at = @At(value = "INVOKE", ordinal = 0,
		target = "Lnet/minecraft/client/gui/hud/InGameHud;drawTexture(IIIIII)V"))
	private void ff777$customCrosshair(InGameHud hud, int x, int y, int u, int v, int width, int height, Operation<Void> original) {
		FF777Core core = FF777Core.get();
		if (core == null) {
			original.call(hud, x, y, u, v, width, height);
			return;
		}
		// Vanilla draws its crosshair with an inverting blend; the custom one uses its own colors.
		GlStateManager.blendFuncSeparate(770, 771, 1, 0);
		MinecraftClient mc = MinecraftClient.getInstance();
		boolean drawn = core.renderCrosshair(new McCanvas(mc.textRenderer), x + 7, y + 7);
		GlStateManager.color(1f, 1f, 1f, 1f);
		GlStateManager.enableTexture();
		mc.getTextureManager().bindTexture(DrawableHelper.GUI_ICONS_TEXTURE);
		GlStateManager.enableBlend();
		GlStateManager.blendFuncSeparate(775, 769, 1, 0);
		if (!drawn) {
			original.call(hud, x, y, u, v, width, height);
		}
	}
}

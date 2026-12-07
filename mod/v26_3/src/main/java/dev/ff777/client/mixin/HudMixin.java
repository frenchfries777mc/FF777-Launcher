package dev.ff777.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.ff777.client.platform.McCanvas;
import dev.ff777.core.FF777Core;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Swaps only the crosshair image. The game still decides when a crosshair is drawn (first person,
 * spectator rules, F3 crosshair) and still draws its own attack indicator below it.
 */
@Mixin(Hud.class)
abstract class HudMixin {
	@WrapOperation(method = "extractCrosshair", at = @At(value = "INVOKE", ordinal = 0,
		target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
	private void ff777$customCrosshair(GuiGraphicsExtractor graphics, RenderPipeline pipeline, Identifier sprite,
			int x, int y, int width, int height, Operation<Void> original) {
		FF777Core core = FF777Core.get();
		if (core == null || !core.renderCrosshair(new McCanvas(graphics, Minecraft.getInstance().font), x + width / 2, y + height / 2)) {
			original.call(graphics, pipeline, sprite, x, y, width, height);
		}
	}
}

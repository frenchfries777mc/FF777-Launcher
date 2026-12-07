package dev.ff777.client.mixin;

import dev.ff777.core.FF777Core;
import dev.ff777.core.module.BlockOutlineModule;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Recolors the block outline. The high-contrast accessibility outline is left exactly as vanilla draws it. */
@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
	@ModifyArgs(method = "submitBlockOutline", at = @At(value = "INVOKE", ordinal = 1,
		target = "Lnet/minecraft/client/renderer/LevelRenderer;submitHitOutline(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/rendertype/RenderType;Lnet/minecraft/client/renderer/state/level/BlockOutlineRenderState;IFZ)V"))
	private void ff777$outline(Args args) {
		FF777Core core = FF777Core.get();
		BlockOutlineModule outline = core == null ? null : core.blockOutline();
		BlockOutlineRenderState state = args.get(3);
		if (outline == null || state.highContrast()) {
			return;
		}
		args.set(4, outline.argb());
		args.set(5, (Float) args.get(5) * outline.widthMultiplier());
	}
}

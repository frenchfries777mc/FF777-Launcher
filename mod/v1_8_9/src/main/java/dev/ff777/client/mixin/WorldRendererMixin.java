package dev.ff777.client.mixin;

import dev.ff777.core.FF777Core;
import dev.ff777.core.module.BlockOutlineModule;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Recolors and thickens the block outline. Nothing else about how or when it is drawn changes. */
@Mixin(WorldRenderer.class)
abstract class WorldRendererMixin {
	private static BlockOutlineModule ff777$outline() {
		FF777Core core = FF777Core.get();
		return core == null ? null : core.blockOutline();
	}

	@ModifyArgs(method = "drawBlockOutline", at = @At(value = "INVOKE", ordinal = 0,
		target = "Lcom/mojang/blaze3d/platform/GlStateManager;color(FFFF)V"))
	private void ff777$color(Args args) {
		BlockOutlineModule outline = ff777$outline();
		if (outline == null) {
			return;
		}
		int argb = outline.argb();
		args.set(0, ((argb >> 16) & 0xFF) / 255f);
		args.set(1, ((argb >> 8) & 0xFF) / 255f);
		args.set(2, (argb & 0xFF) / 255f);
		args.set(3, ((argb >>> 24) & 0xFF) / 255f);
	}

	@ModifyArg(method = "drawBlockOutline", at = @At(value = "INVOKE", ordinal = 0, remap = false,
		target = "Lorg/lwjgl/opengl/GL11;glLineWidth(F)V"))
	private float ff777$width(float width) {
		BlockOutlineModule outline = ff777$outline();
		return outline == null ? width : width * outline.widthMultiplier();
	}
}

package dev.ff777.client.mixin;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.ff777.client.platform.OutlineRenderTypes;
import dev.ff777.core.FF777Core;
import dev.ff777.core.module.BlockOutlineModule;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderBuffers;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Recolors and thickens the block outline. Nothing else about how or when it is drawn changes. */
@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
	@Shadow
	@Final
	private RenderBuffers renderBuffers;

	private static BlockOutlineModule ff777$outline() {
		FF777Core core = FF777Core.get();
		return core == null ? null : core.blockOutline();
	}

	@ModifyArg(method = "renderLevel", index = 1, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/LevelRenderer;renderHitOutline(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/entity/Entity;DDDLnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V"))
	private VertexConsumer ff777$thickerLines(VertexConsumer vanilla) {
		BlockOutlineModule outline = ff777$outline();
		if (outline == null || outline.widthMultiplier() == 1f) {
			return vanilla;
		}
		return renderBuffers.bufferSource().getBuffer(OutlineRenderTypes.lines(outline.widthMultiplier()));
	}

	@ModifyArgs(method = "renderHitOutline", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/LevelRenderer;renderShape(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/phys/shapes/VoxelShape;DDDFFFF)V"))
	private void ff777$color(Args args) {
		BlockOutlineModule outline = ff777$outline();
		if (outline == null) {
			return;
		}
		int argb = outline.argb();
		args.set(6, ((argb >> 16) & 0xFF) / 255f);
		args.set(7, ((argb >> 8) & 0xFF) / 255f);
		args.set(8, (argb & 0xFF) / 255f);
		args.set(9, ((argb >>> 24) & 0xFF) / 255f);
	}
}

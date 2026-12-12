package dev.ff777.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ff777.core.FF777Core;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScreenEffectRenderer.class)
abstract class ScreenEffectRendererMixin {
	/** Low fire: the fire overlay is drawn lower on the screen. */
	@Inject(method = "submitFire", at = @At("HEAD"))
	private static void ff777$lowFire(PoseStack poseStack, SubmitNodeCollector collector, TextureAtlasSprite sprite, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		poseStack.pushPose();
		poseStack.translate(0.0f, core == null ? 0.0f : -core.overlays().fireOffset(), 0.0f);
	}

	@Inject(method = "submitFire", at = @At("RETURN"))
	private static void ff777$lowFireEnd(PoseStack poseStack, SubmitNodeCollector collector, TextureAtlasSprite sprite, CallbackInfo ci) {
		poseStack.popPose();
	}
}

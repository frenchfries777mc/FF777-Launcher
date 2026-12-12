package dev.ff777.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.ff777.core.FF777Core;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LightmapRenderStateExtractor.class)
abstract class LightTextureMixin {
	/**
	 * Fullbright: the lightmap is built with a higher gamma; the player's own option is not changed.
	 * The gamma option is the first Double read in this method (checked against the bytecode of this version).
	 */
	@ModifyExpressionValue(method = "extract", at = @At(value = "INVOKE", target = "Ljava/lang/Double;floatValue()F", ordinal = 0))
	private float ff777$fullbright(float original) {
		FF777Core core = FF777Core.get();
		return core == null ? original : core.fullbright().gamma(original);
	}
}

package dev.ff777.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.ff777.core.FF777Core;
import net.minecraft.client.renderer.LightTexture;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LightTexture.class)
abstract class LightTextureMixin {
	/** Fullbright: the lightmap is built with a higher gamma; the player's own option is not changed. */
	@ModifyExpressionValue(method = "updateLightTexture", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Options;gamma:D", opcode = Opcodes.GETFIELD))
	private double ff777$fullbright(double original) {
		FF777Core core = FF777Core.get();
		return core == null ? original : core.fullbright().gamma((float) original);
	}
}

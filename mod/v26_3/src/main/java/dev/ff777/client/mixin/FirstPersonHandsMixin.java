package dev.ff777.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.ff777.core.FF777Core;
import net.minecraft.client.player.FirstPersonHandsAndItems;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FirstPersonHandsAndItems.class)
abstract class FirstPersonHandsMixin {
	/** Old animations: the held item does not dip during the attack cooldown. */
	@ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getItemSwapScale(F)F"))
	private float ff777$noCooldownDip(float original) {
		FF777Core core = FF777Core.get();
		return core != null && core.oldAnimations().noCooldownDip() ? 1f : original;
	}
}

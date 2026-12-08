package dev.ff777.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ff777.core.FF777Core;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(KeyboardInput.class)
abstract class KeyboardInputMixin {
	@Shadow
	@Final
	private Options options;

	/** Toggle sneak: the sneak key counts as held while toggled. Only the sneak key is touched. */
	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;isDown()Z"))
	private boolean ff777$toggleSneak(KeyMapping key, Operation<Boolean> original) {
		boolean down = original.call(key);
		FF777Core core = FF777Core.get();
		return core != null && key == options.keyShift ? core.toggleSneak().sneakDown(down) : down;
	}
}

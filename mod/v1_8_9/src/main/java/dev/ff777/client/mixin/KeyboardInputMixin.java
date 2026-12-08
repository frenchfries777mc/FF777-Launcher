package dev.ff777.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ff777.core.FF777Core;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(KeyboardInput.class)
abstract class KeyboardInputMixin {
	/** Toggle sneak: the sneak key counts as held while toggled. Only the sneak key is touched. */
	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/option/KeyBinding;isPressed()Z"))
	private boolean ff777$toggleSneak(KeyBinding key, Operation<Boolean> original) {
		boolean down = original.call(key);
		FF777Core core = FF777Core.get();
		return core != null && key == MinecraftClient.getInstance().options.sneakKey ? core.toggleSneak().sneakDown(down) : down;
	}
}

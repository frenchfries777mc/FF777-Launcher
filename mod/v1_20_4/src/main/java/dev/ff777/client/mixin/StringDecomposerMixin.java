package dev.ff777.client.mixin;

import dev.ff777.core.FF777Core;
import net.minecraft.util.StringDecomposer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(StringDecomposer.class)
abstract class StringDecomposerMixin {
	/** Streamer mode: the player's own name is replaced in every text the game draws or measures. */
	@ModifyVariable(method = "iterateFormatted(Ljava/lang/String;ILnet/minecraft/network/chat/Style;Lnet/minecraft/network/chat/Style;Lnet/minecraft/util/FormattedCharSink;)Z",
		at = @At("HEAD"), argsOnly = true, index = 0)
	private static String ff777$streamer(String text) {
		FF777Core core = FF777Core.get();
		return core == null ? text : core.filterText(text);
	}
}

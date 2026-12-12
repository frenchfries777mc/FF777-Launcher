package dev.ff777.client.mixin;

import dev.ff777.core.FF777Core;
import net.minecraft.client.font.TextRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(TextRenderer.class)
abstract class TextRendererMixin {
	/** Streamer mode: the player's own name is replaced in every text the game draws or measures. */
	@ModifyVariable(method = {"draw(Ljava/lang/String;FFIZ)I", "getStringWidth(Ljava/lang/String;)I"}, at = @At("HEAD"), argsOnly = true, index = 1)
	private String ff777$streamer(String text) {
		FF777Core core = FF777Core.get();
		return core == null || text == null ? text : core.filterText(text);
	}
}

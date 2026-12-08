package dev.ff777.client.mixin;

import dev.ff777.core.FF777Core;
import dev.ff777.core.module.ChatModule;
import java.util.List;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.text.LiteralText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Chat timestamps, folding of repeated messages and a longer history (Better chat module). */
@Mixin(ChatHud.class)
abstract class ChatHudMixin {
	@Shadow
	@Final
	private List<ChatHudLine> messages;

	@Shadow
	public abstract void reset();

	// Only the entry point for new messages: the private method is also called to re-wrap old lines.
	@ModifyVariable(method = "addMessage(Lnet/minecraft/text/Text;I)V", at = @At("HEAD"), argsOnly = true)
	private Text ff777$decorate(Text message) {
		FF777Core core = FF777Core.get();
		if (core == null || message == null) {
			return message;
		}
		ChatModule chat = core.chat();
		long now = System.currentTimeMillis();
		int count = chat.onMessage(message.asUnformattedString(), now);
		Text out = message;
		if (count > 1 && !messages.isEmpty()) {
			messages.remove(0);
			reset();
			out = message.copy().append(gray(ChatModule.countSuffix(count)));
		}
		if (chat.timestamps()) {
			out = new LiteralText("").append(gray(chat.timestamp(now))).append(out);
		}
		return out;
	}

	private static Text gray(String text) {
		return new LiteralText(text).setStyle(new Style().setFormatting(Formatting.GRAY));
	}

	@ModifyConstant(method = "addMessage(Lnet/minecraft/text/Text;IIZ)V", constant = @Constant(intValue = 100))
	private int ff777$history(int vanilla) {
		FF777Core core = FF777Core.get();
		return core == null ? vanilla : core.chat().historyLimit();
	}

	@Inject(method = "clear", at = @At("HEAD"))
	private void ff777$cleared(CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		if (core != null) {
			core.chat().onChatCleared();
		}
	}
}

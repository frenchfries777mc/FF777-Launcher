package dev.ff777.client.mixin;

import dev.ff777.core.FF777Core;
import dev.ff777.core.module.ChatModule;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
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
@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
	@Shadow
	@Final
	private List<GuiMessage> allMessages;

	@Shadow
	private void refreshTrimmedMessage() {
	}

	// Only the entry point for new messages: the private method is also called to re-wrap old lines.
	@ModifyVariable(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V", at = @At("HEAD"), argsOnly = true)
	private Component ff777$decorate(Component message) {
		FF777Core core = FF777Core.get();
		if (core == null || message == null) {
			return message;
		}
		ChatModule chat = core.chat();
		long now = System.currentTimeMillis();
		int count = chat.onMessage(message.getString(), now);
		Component out = message;
		if (count > 1 && !allMessages.isEmpty()) {
			allMessages.remove(0);
			refreshTrimmedMessage();
			out = message.copy().append(Component.literal(ChatModule.countSuffix(count)).withStyle(ChatFormatting.GRAY));
		}
		if (chat.timestamps()) {
			out = Component.empty().append(Component.literal(chat.timestamp(now)).withStyle(ChatFormatting.GRAY)).append(out);
		}
		return out;
	}

	@ModifyConstant(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;ILnet/minecraft/client/GuiMessageTag;Z)V", constant = @Constant(intValue = 100))
	private int ff777$history(int vanilla) {
		FF777Core core = FF777Core.get();
		return core == null ? vanilla : core.chat().historyLimit();
	}

	@Inject(method = "clearMessages", at = @At("HEAD"))
	private void ff777$cleared(boolean clearSentHistory, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		if (core != null) {
			core.chat().onChatCleared();
		}
	}
}

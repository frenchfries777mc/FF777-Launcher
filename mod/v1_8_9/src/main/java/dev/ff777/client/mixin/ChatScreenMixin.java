package dev.ff777.client.mixin;

import dev.ff777.core.FF777Core;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A "copy" button on the chat screen that opens the list of recent chat lines. */
@Mixin(ChatScreen.class)
abstract class ChatScreenMixin extends Screen {
	@Unique
	private ButtonWidget ff777$copyButton;

	@Inject(method = "init", at = @At("TAIL"))
	private void ff777$addButton(CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		ff777$copyButton = null;
		if (core != null && core.chat().isActive()) {
			ff777$copyButton = new ButtonWidget(778, width - 52, 4, 48, 16, core.lang().t("chat.copyButton"));
			buttons.add(ff777$copyButton);
		}
	}

	// ChatScreen handles clicks itself, so the button is checked here rather than through buttonClicked.
	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	private void ff777$click(int mouseX, int mouseY, int button, CallbackInfo ci) {
		ButtonWidget b = ff777$copyButton;
		FF777Core core = FF777Core.get();
		if (button == 0 && b != null && core != null && b.visible && mouseX >= b.x && mouseY >= b.y && mouseX < b.x + b.getWidth() && mouseY < b.y + 16) {
			core.openChatCopy();
			ci.cancel();
		}
	}
}

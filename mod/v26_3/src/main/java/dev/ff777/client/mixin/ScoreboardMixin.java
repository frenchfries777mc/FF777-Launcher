package dev.ff777.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.ff777.core.FF777Core;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sidebar scoreboard: hide it, resize it around its usual spot (right edge, middle), hide the red numbers. */
@Mixin(Hud.class)
abstract class ScoreboardMixin {
	@Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true)
	private void ff777$scoreboard(GuiGraphicsExtractor graphics, Objective objective, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		if (core != null && core.scoreboard().hidden()) {
			ci.cancel();
			return;
		}
		float scale = core == null ? 1f : core.scoreboard().scale();
		Minecraft mc = Minecraft.getInstance();
		float w = mc.getWindow().getGuiScaledWidth();
		float h = mc.getWindow().getGuiScaledHeight() / 2f;
		graphics.pose().pushMatrix();
		graphics.pose().translate(w, h);
		graphics.pose().scale(scale, scale);
		graphics.pose().translate(-w, -h);
	}

	@Inject(method = "displayScoreboardSidebar", at = @At("RETURN"))
	private void ff777$scoreboardEnd(GuiGraphicsExtractor graphics, Objective objective, CallbackInfo ci) {
		graphics.pose().popMatrix();
	}

	/** The lambda that turns one score into a line: an empty score text takes no room and draws nothing. */
	@ModifyExpressionValue(method = "lambda$displayScoreboardSidebar$1", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/scores/PlayerScoreEntry;formatValue(Lnet/minecraft/network/chat/numbers/NumberFormat;)Lnet/minecraft/network/chat/MutableComponent;"))
	private MutableComponent ff777$hideNumbers(MutableComponent original) {
		FF777Core core = FF777Core.get();
		return core != null && core.scoreboard().hideNumbers() ? Component.empty() : original;
	}
}

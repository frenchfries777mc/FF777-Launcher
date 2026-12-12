package dev.ff777.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.GlStateManager;
import dev.ff777.core.FF777Core;
import dev.ff777.core.module.ScoreboardModule;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.util.Window;
import net.minecraft.scoreboard.ScoreboardObjective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sidebar scoreboard: hide it, resize it around its usual spot (right edge, middle), hide the red numbers. */
@Mixin(InGameHud.class)
abstract class ScoreboardMixin {
	@Inject(method = "renderScoreboardObjective", at = @At("HEAD"), cancellable = true)
	private void ff777$scoreboard(ScoreboardObjective objective, Window window, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		if (core != null && core.scoreboard().hidden()) {
			ci.cancel();
			return;
		}
		float scale = core == null ? 1f : core.scoreboard().scale();
		float w = window.getWidth();
		float h = window.getHeight() / 2f;
		GlStateManager.pushMatrix();
		GlStateManager.translate(w, h, 0f);
		GlStateManager.scale(scale, scale, 1f);
		GlStateManager.translate(-w, -h, 0f);
	}

	@Inject(method = "renderScoreboardObjective", at = @At("RETURN"))
	private void ff777$scoreboardEnd(ScoreboardObjective objective, Window window, CallbackInfo ci) {
		GlStateManager.popMatrix();
	}

	@WrapOperation(method = "renderScoreboardObjective", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/font/TextRenderer;getStringWidth(Ljava/lang/String;)I"))
	private int ff777$scoreWidth(TextRenderer font, String text, Operation<Integer> original) {
		FF777Core core = FF777Core.get();
		return core != null && core.scoreboard().hideNumbers() && ScoreboardModule.isScoreText(text) ? 0 : original.call(font, text);
	}

	@WrapOperation(method = "renderScoreboardObjective", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/font/TextRenderer;draw(Ljava/lang/String;III)I"))
	private int ff777$scoreDraw(TextRenderer font, String text, int x, int y, int color, Operation<Integer> original) {
		FF777Core core = FF777Core.get();
		return core != null && core.scoreboard().hideNumbers() && ScoreboardModule.isScoreText(text) ? 0 : original.call(font, text, x, y, color);
	}
}

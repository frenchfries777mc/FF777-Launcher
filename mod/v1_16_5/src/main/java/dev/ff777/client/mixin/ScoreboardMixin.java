package dev.ff777.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ff777.core.FF777Core;
import dev.ff777.core.module.ScoreboardModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Gui;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sidebar scoreboard: hide it, resize it around its usual spot (right edge, middle), hide the red numbers. */
@Mixin(Gui.class)
abstract class ScoreboardMixin {
	@Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true)
	private void ff777$scoreboard(PoseStack poseStack, Objective objective, CallbackInfo ci) {
		FF777Core core = FF777Core.get();
		if (core != null && core.scoreboard().hidden()) {
			ci.cancel();
			return;
		}
		float scale = core == null ? 1f : core.scoreboard().scale();
		Minecraft mc = Minecraft.getInstance();
		float w = mc.getWindow().getGuiScaledWidth();
		float h = mc.getWindow().getGuiScaledHeight() / 2f;
		poseStack.pushPose();
		poseStack.translate(w, h, 0);
		poseStack.scale(scale, scale, 1f);
		poseStack.translate(-w, -h, 0);
	}

	@Inject(method = "displayScoreboardSidebar", at = @At("RETURN"))
	private void ff777$scoreboardEnd(PoseStack poseStack, Objective objective, CallbackInfo ci) {
		poseStack.popPose();
	}

	@WrapOperation(method = "displayScoreboardSidebar", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;width(Ljava/lang/String;)I"))
	private int ff777$scoreWidth(Font font, String text, Operation<Integer> original) {
		FF777Core core = FF777Core.get();
		return core != null && core.scoreboard().hideNumbers() && ScoreboardModule.isScoreText(text) ? 0 : original.call(font, text);
	}

	@WrapOperation(method = "displayScoreboardSidebar", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;draw(Lcom/mojang/blaze3d/vertex/PoseStack;Ljava/lang/String;FFI)I"))
	private int ff777$scoreDraw(Font font, PoseStack poseStack, String text, float x, float y, int color, Operation<Integer> original) {
		FF777Core core = FF777Core.get();
		return core != null && core.scoreboard().hideNumbers() && ScoreboardModule.isScoreText(text) ? 0 : original.call(font, poseStack, text, x, y, color);
	}
}

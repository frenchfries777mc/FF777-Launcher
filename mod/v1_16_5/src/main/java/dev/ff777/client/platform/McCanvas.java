package dev.ff777.client.platform;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ff777.core.render.Canvas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.ItemStack;

/** 1.16.5 drawing: PoseStack + GuiComponent statics; items still use the global matrix. */
public final class McCanvas implements Canvas {
	private final PoseStack pose;
	private final Font font;

	public McCanvas(PoseStack pose, Font font) {
		this.pose = pose;
		this.font = font;
	}

	@Override
	public void fill(int x1, int y1, int x2, int y2, int argb) {
		GuiComponent.fill(pose, x1, y1, x2, y2, argb);
	}

	@Override
	public void text(String text, int x, int y, int argb, boolean shadow) {
		if (shadow) {
			font.drawShadow(pose, text, x, y, argb);
		} else {
			font.draw(pose, text, x, y, argb);
		}
	}

	@Override
	public int textWidth(String text) {
		return font.width(text);
	}

	@Override
	public int lineHeight() {
		return font.lineHeight;
	}

	@Override
	public void item(Object itemHandle, int x, int y) {
		if (itemHandle instanceof ItemStack) {
			Minecraft.getInstance().getItemRenderer().renderGuiItem((ItemStack) itemHandle, x, y);
		}
	}

	@Override
	public void itemWithCount(Object itemHandle, int x, int y) {
		if (itemHandle instanceof ItemStack) {
			Minecraft mc = Minecraft.getInstance();
			mc.getItemRenderer().renderGuiItem((ItemStack) itemHandle, x, y);
			mc.getItemRenderer().renderGuiItemDecorations(mc.font, (ItemStack) itemHandle, x, y);
		}
	}

	@Override
	public void effectIcon(Object effectHandle, int x, int y, int size) {
		if (effectHandle instanceof MobEffect) {
			TextureAtlasSprite sprite = Minecraft.getInstance().getMobEffectTextures().get((MobEffect) effectHandle);
			Minecraft.getInstance().getTextureManager().bind(sprite.atlas().location());
			RenderSystem.enableBlend();
			RenderSystem.color4f(1f, 1f, 1f, 1f);
			GuiComponent.blit(pose, x, y, 0, size, size, sprite);
		}
	}

	@Override
	public boolean image(java.io.File file, int x, int y, int w, int h) {
		int[] size = ImageCache.get(file);
		if (size == null) {
			return false;
		}
		Minecraft.getInstance().getTextureManager().bind(ImageCache.id());
		RenderSystem.enableBlend();
		RenderSystem.color4f(1f, 1f, 1f, 1f);
		GuiComponent.blit(pose, x, y, w, h, 0f, 0f, size[0], size[1], size[0], size[1]);
		return true;
	}

	@Override
	public int width() {
		return Minecraft.getInstance().getWindow().getGuiScaledWidth();
	}

	@Override
	public int height() {
		return Minecraft.getInstance().getWindow().getGuiScaledHeight();
	}

	@Override
	public void enableClip(int x1, int y1, int x2, int y2) {
		// GL scissor works in framebuffer pixels with the origin at the bottom left.
		Window window = Minecraft.getInstance().getWindow();
		double scale = window.getGuiScale();
		int px = (int) Math.round(x1 * scale);
		int py = (int) Math.round(window.getHeight() - y2 * scale);
		int pw = (int) Math.round((x2 - x1) * scale);
		int ph = (int) Math.round((y2 - y1) * scale);
		RenderSystem.enableScissor(px, Math.max(0, py), Math.max(0, pw), Math.max(0, ph));
	}

	@Override
	public void disableClip() {
		RenderSystem.disableScissor();
	}

	@Override
	public void pushTransform(int x, int y, float scale) {
		// 1.16.5 still draws through the fixed-function model-view matrix (items ignore the PoseStack), so the
		// transform goes there: it applies to fills, text and items alike.
		RenderSystem.pushMatrix();
		RenderSystem.translatef((float) x, (float) y, 0f);
		RenderSystem.scalef(scale, scale, 1f);
	}

	@Override
	public void popTransform() {
		RenderSystem.popMatrix();
	}
}

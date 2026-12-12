package dev.ff777.client.platform;

import dev.ff777.core.render.Canvas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.ItemStack;

public final class McCanvas implements Canvas {
	private final GuiGraphics graphics;
	private final Font font;

	public McCanvas(GuiGraphics graphics, Font font) {
		this.graphics = graphics;
		this.font = font;
	}

	@Override
	public void fill(int x1, int y1, int x2, int y2, int argb) {
		graphics.fill(x1, y1, x2, y2, argb);
	}

	@Override
	public void text(String text, int x, int y, int argb, boolean shadow) {
		graphics.drawString(font, text, x, y, argb, shadow);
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
		if (itemHandle instanceof ItemStack stack) {
			graphics.renderItem(stack, x, y);
		}
	}

	@Override
	public void itemWithCount(Object itemHandle, int x, int y) {
		if (itemHandle instanceof ItemStack stack) {
			graphics.renderItem(stack, x, y);
			graphics.renderItemDecorations(font, stack, x, y);
		}
	}

	@Override
	public void effectIcon(Object effectHandle, int x, int y, int size) {
		if (effectHandle instanceof MobEffect effect) {
			graphics.blit(x, y, 0, size, size, Minecraft.getInstance().getMobEffectTextures().get(effect));
		}
	}

	@Override
	public boolean image(java.io.File file, int x, int y, int w, int h) {
		int[] size = ImageCache.get(file);
		if (size == null) {
			return false;
		}
		graphics.blit(ImageCache.id(), x, y, w, h, 0f, 0f, size[0], size[1], size[0], size[1]);
		return true;
	}

	@Override
	public int width() {
		return graphics.guiWidth();
	}

	@Override
	public int height() {
		return graphics.guiHeight();
	}

	@Override
	public void enableClip(int x1, int y1, int x2, int y2) {
		graphics.enableScissor(x1, y1, x2, y2);
	}

	@Override
	public void disableClip() {
		graphics.disableScissor();
	}

	@Override
	public void pushTransform(int x, int y, float scale) {
		graphics.pose().pushPose();
		graphics.pose().translate((float) x, (float) y, 0f);
		graphics.pose().scale(scale, scale, 1f);
	}

	@Override
	public void popTransform() {
		graphics.pose().popPose();
	}
}

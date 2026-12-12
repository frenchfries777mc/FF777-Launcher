package dev.ff777.client.platform;

import dev.ff777.core.render.Canvas;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.ItemStack;

public final class McCanvas implements Canvas {
	private final GuiGraphicsExtractor graphics;
	private final Font font;

	public McCanvas(GuiGraphicsExtractor graphics, Font font) {
		this.graphics = graphics;
		this.font = font;
	}

	@Override
	public void fill(int x1, int y1, int x2, int y2, int argb) {
		graphics.fill(x1, y1, x2, y2, argb);
	}

	@Override
	public void text(String text, int x, int y, int argb, boolean shadow) {
		graphics.text(font, text, x, y, argb, shadow);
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
			graphics.item(stack, x, y);
		}
	}

	@Override
	public void itemWithCount(Object itemHandle, int x, int y) {
		if (itemHandle instanceof ItemStack stack) {
			graphics.item(stack, x, y);
			graphics.itemDecorations(font, stack, x, y);
		}
	}

	@Override
	@SuppressWarnings("unchecked")
	public void effectIcon(Object effectHandle, int x, int y, int size) {
		if (effectHandle instanceof Holder<?> holder && holder.value() instanceof MobEffect) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Hud.getMobEffectSprite((Holder<MobEffect>) holder), x, y, size, size);
		}
	}

	@Override
	public boolean image(java.io.File file, int x, int y, int w, int h) {
		int[] size = ImageCache.get(file);
		if (size == null) {
			return false;
		}
		graphics.blit(RenderPipelines.GUI_TEXTURED, ImageCache.id(), x, y, 0f, 0f, w, h, size[0], size[1], size[0], size[1]);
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
		graphics.pose().pushMatrix();
		graphics.pose().translate((float) x, (float) y);
		graphics.pose().scale(scale, scale);
	}

	@Override
	public void popTransform() {
		graphics.pose().popMatrix();
	}
}

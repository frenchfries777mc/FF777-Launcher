package dev.ff777.client.platform;

import com.mojang.blaze3d.platform.GlStateManager;
import dev.ff777.core.render.Canvas;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.util.Window;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.GL11;

/** 1.8.9 drawing: fixed-function OpenGL through DrawableHelper, TextRenderer and ItemRenderer. */
public final class McCanvas implements Canvas {
	private static final Identifier INVENTORY = new Identifier("textures/gui/container/inventory.png");
	private final TextRenderer font;
	private final Window window;

	public McCanvas(TextRenderer font) {
		this.font = font;
		this.window = new Window(MinecraftClient.getInstance());
	}

	@Override
	public void fill(int x1, int y1, int x2, int y2, int argb) {
		DrawableHelper.fill(x1, y1, x2, y2, argb);
	}

	@Override
	public void text(String text, int x, int y, int argb, boolean shadow) {
		font.draw(text, (float) x, (float) y, argb, shadow);
		GlStateManager.color(1f, 1f, 1f, 1f);
	}

	@Override
	public boolean image(java.io.File file, int x, int y, int w, int h) {
		int[] size = ImageCache.get(file);
		if (size == null) {
			return false;
		}
		GlStateManager.enableBlend();
		GlStateManager.color(1f, 1f, 1f, 1f);
		MinecraftClient.getInstance().getTextureManager().bindTexture(ImageCache.id());
		DrawableHelper.drawTexture(x, y, 0f, 0f, size[0], size[1], w, h, size[0], size[1]);
		return true;
	}

	@Override
	public int textWidth(String text) {
		return font.getStringWidth(text);
	}

	@Override
	public int lineHeight() {
		return font.fontHeight;
	}

	@Override
	public void item(Object itemHandle, int x, int y) {
		if (itemHandle instanceof ItemStack) {
			GlStateManager.enableRescaleNormal();
			DiffuseLighting.enableNormally();
			MinecraftClient.getInstance().getItemRenderer().renderInGuiWithOverrides((ItemStack) itemHandle, x, y);
			DiffuseLighting.disable();
			GlStateManager.disableRescaleNormal();
			GlStateManager.enableBlend();
		}
	}

	@Override
	public void itemWithCount(Object itemHandle, int x, int y) {
		if (itemHandle instanceof ItemStack) {
			// The game's overlay code leaves lighting and the depth test switched on, which would grey out
			// everything drawn after it: put both back the way they were.
			boolean depth = org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_DEPTH_TEST);
			item(itemHandle, x, y);
			MinecraftClient.getInstance().getItemRenderer().renderGuiItemOverlay(font, (ItemStack) itemHandle, x, y);
			GlStateManager.disableLighting();
			if (depth) {
				GlStateManager.enableDepthTest();
			} else {
				GlStateManager.disableDepthTest();
			}
			GlStateManager.enableBlend();
			GlStateManager.color(1f, 1f, 1f, 1f);
		}
	}

	@Override
	public void effectIcon(Object effectHandle, int x, int y, int size) {
		if (effectHandle instanceof StatusEffect && ((StatusEffect) effectHandle).hasIcon()) {
			int icon = ((StatusEffect) effectHandle).getIconLevel();
			GlStateManager.color(1f, 1f, 1f, 1f);
			GlStateManager.enableBlend();
			MinecraftClient.getInstance().getTextureManager().bindTexture(INVENTORY);
			DrawableHelper.drawTexture(x, y, icon % 8 * 18, 198 + icon / 8 * 18, 18, 18, size, size, 256, 256);
		}
	}

	@Override
	public int width() {
		return window.getWidth();
	}

	@Override
	public int height() {
		return window.getHeight();
	}

	@Override
	public void enableClip(int x1, int y1, int x2, int y2) {
		// GL scissor works in framebuffer pixels with the origin at the bottom left.
		int scale = window.getScaleFactor();
		int framebufferHeight = MinecraftClient.getInstance().height;
		GL11.glEnable(GL11.GL_SCISSOR_TEST);
		GL11.glScissor(x1 * scale, Math.max(0, framebufferHeight - y2 * scale), Math.max(0, (x2 - x1) * scale), Math.max(0, (y2 - y1) * scale));
	}

	@Override
	public void disableClip() {
		GL11.glDisable(GL11.GL_SCISSOR_TEST);
	}

	@Override
	public void pushTransform(int x, int y, float scale) {
		GlStateManager.pushMatrix();
		GlStateManager.translate((float) x, (float) y, 0f);
		GlStateManager.scale(scale, scale, 1f);
	}

	@Override
	public void popTransform() {
		GlStateManager.popMatrix();
	}
}
